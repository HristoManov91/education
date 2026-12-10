"""Run actual fixed debuggee JVMs and independent no-debug regressions (Linux/macOS).

Only trusted checked-in source files are compiled/executed. The runner owns every
process group; no external PID, host, port, generated source or arbitrary tool.
"""
from collections import Counter
from hashlib import sha256
import os
from pathlib import Path
import signal
import subprocess
import tempfile
import unittest

HERE = Path(__file__).resolve().parent
SOURCES = (HERE / 'library/CatalogLibrary.java', HERE / 'fixture/Target.java',
           HERE / 'probe/DebugLab.java')
ENV = {key: value for key, value in os.environ.items()
       if key not in {'JAVA_TOOL_OPTIONS', 'JDK_JAVA_OPTIONS', '_JAVA_OPTIONS',
                      'JDK_JAVAC_OPTIONS', 'CLASSPATH'}}


def run(args, *, success=True, timeout=30):
    with subprocess.Popen([str(x) for x in args], cwd=HERE, env=ENV,
                          stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                          start_new_session=True, text=True) as process:
        try:
            out, err = process.communicate(timeout=timeout)
        except subprocess.TimeoutExpired:
            try:
                os.killpg(process.pid, signal.SIGKILL)
            except ProcessLookupError:
                pass
            process.communicate(timeout=5)
            raise AssertionError('owned process group exceeded outer deadline') from None
        if len(out) > 32768 or len(err) > 32768:
            raise AssertionError('fixture output exceeded budget')
        if success and process.returncode != 0:
            raise AssertionError(f'fixed fixture failed: {process.returncode}\n{out}\n{err}')
        return process.returncode, out, err


class RuntimeTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temp = tempfile.TemporaryDirectory(prefix='education-jdi-')
        cls.addClassCleanup(cls.temp.cleanup)
        root = Path(cls.temp.name)
        cls.lib, cls.target, cls.no_debug, cls.probe = (root / x for x in ('lib', 'target', 'no-debug', 'probe'))
        for directory in (cls.lib, cls.target, cls.no_debug, cls.probe):
            directory.mkdir()
        cls.jar = root / 'catalog.jar'
        run(['javac', '-g', '-d', cls.lib, SOURCES[0]])
        run(['jar', '--create', '--file', cls.jar, '-C', cls.lib, '.'])
        run(['javac', '-g', '-cp', cls.jar, '-d', cls.target, SOURCES[1]])
        run(['javac', '-g:none', '-cp', cls.jar, '-d', cls.no_debug, SOURCES[1]])
        run(['javac', '--add-modules', 'jdk.jdi', '-g', '-d', cls.probe, SOURCES[2]])
        cls.protected = (*SOURCES, cls.jar, *sorted(root.glob('**/*.class')))
        cls.baseline = cls.snapshot()

    @classmethod
    def snapshot(cls):
        return {p: sha256(p.read_bytes()).hexdigest() for p in cls.protected}

    def tearDown(self):
        self.assertEqual(self.baseline, self.snapshot(), 'debugging changed protected source/bytecode')

    def debug(self, scenario, *, no_debug=False):
        _, out, err = run(['java', '--add-modules', 'jdk.jdi', '-cp', self.probe,
                           'edu.debug.probe.DebugLab', scenario,
                           self.no_debug if no_debug else self.target, self.jar, SOURCES[1]])
        self.assertEqual('', err)
        lines = out.splitlines()
        self.assertEqual(1, lines.count('EVIDENCE cleanup=child-exited'))
        return lines

    def normal(self, scenario):
        _, out, err = run(['java', '-cp', str(self.target) + os.pathsep + str(self.jar),
                           'edu.debug.fixture.Target', scenario])
        self.assertEqual('', err)
        return out.splitlines()

    def complete(self, lines, evidence, output):
        self.assertEqual(Counter(evidence + ['EVIDENCE requests=0', 'EVIDENCE suspend=ALL',
                         'EVIDENCE cleanup=child-exited']), Counter(x for x in lines if x.startswith('EVIDENCE ')))
        self.assertEqual(output + ['DONE'], [x for x in lines if not x.startswith('EVIDENCE ')])
        self.assertLess(lines.index('EVIDENCE requests=0'), lines.index('DONE'))
        self.assertEqual('EVIDENCE cleanup=child-exited', lines[-1])

    def test_stream_breakpoint_reads_actual_scale_values(self):
        lines = self.debug('STREAM')
        self.complete(lines, ['EVIDENCE price=keyboard:1', 'EVIDENCE price=keyboard:2',
                      'EVIDENCE price=headphones:2', 'EVIDENCE price=monitor:2', 'EVIDENCE price=mouse:2'],
                      ['RESULT stream=keyboard,keyboard,headphones'])
        self.assertLess(lines.index('EVIDENCE price=keyboard:1'), lines.index('EVIDENCE price=keyboard:2'))

    def test_stream_regression_without_debugger(self):
        self.assertEqual(['RESULT stream=keyboard,keyboard,headphones', 'DONE'], self.normal('stream-bug'))
        self.assertEqual(['RESULT stream=keyboard,headphones', 'DONE'], self.normal('stream-fixed'))

    def test_method_entry_reads_real_direct_reflective_proxy_stacks(self):
        lines = self.debug('CALLS')
        self.complete(lines, ['EVIDENCE call=direct:2', 'EVIDENCE call=reflective:3',
                      'EVIDENCE call=viaProxy:4'], ['RESULT calls=4,6,8'])
        self.assertEqual(['EVIDENCE call=direct:2', 'EVIDENCE call=reflective:3', 'EVIDENCE call=viaProxy:4'],
                         [x for x in lines if x.startswith('EVIDENCE call=')])

    def test_real_separate_jar_required_for_library_execution(self):
        self.assertFalse((self.target / 'edu/debug/lib/CatalogLibrary.class').exists())
        self.assertEqual(['RESULT calls=4,6,8', 'DONE'], self.normal('calls'))
        status, out, err = run(['java', '-cp', self.target, 'edu.debug.fixture.Target', 'calls'], success=False)
        self.assertNotEqual(0, status)
        self.assertIn('NoClassDefFoundError: edu/debug/lib/CatalogLibrary', err)
        self.assertNotIn('RESULT calls=', out)

    def test_suspend_none_library_event_without_frame_access(self):
        lines = self.debug('LOGPOINTS')
        self.complete(lines, ['EVIDENCE logpoint=quote:NONE'] * 3, ['RESULT calls=4,6,8'])
        self.assertEqual(self.normal('calls'), [x for x in lines if not x.startswith('EVIDENCE ')])

    def test_dependent_breakpoint_one_shot_same_thread_and_path(self):
        lines = self.debug('DEPENDENT')
        self.complete(lines, ['EVIDENCE arm=40', 'EVIDENCE dependent=40:same-thread'],
                      ['OUT 10', 'OUT 30', 'OUT 40', 'OUT 50', 'RESULT dependent=complete'])
        self.assertLess(lines.index('EVIDENCE arm=40'), lines.index('EVIDENCE dependent=40:same-thread'))

    def test_race_observes_both_missing_checks_under_thread_suspend(self):
        self.complete(self.debug('RACE'), ['EVIDENCE race=race-a:true', 'EVIDENCE race=race-b:true'],
                      ['RESULT race=2'])

    def test_race_regression_without_debugger_or_timing_luck(self):
        for _ in range(3):
            self.assertEqual(['RESULT race=2', 'DONE'], self.normal('race-bug'))
            self.assertEqual(['RESULT race=1', 'DONE'], self.normal('race-fixed'))

    def test_step_over_captures_before_after_and_cleans_up(self):
        lines = self.debug('STEP')
        self.complete(lines, ['EVIDENCE step-before=2', 'EVIDENCE step-after=5'], ['RESULT step=5'])
        self.assertLess(lines.index('EVIDENCE step-before=2'), lines.index('EVIDENCE step-after=5'))

    def test_absent_debug_information_is_unknown_not_invented_evidence(self):
        self.assertEqual(['EVIDENCE stopped=DEBUG_INFO_MISSING', 'EVIDENCE cleanup=child-exited'],
                         self.debug('NO_DEBUG_INFO', no_debug=True))

    def test_event_budget_stops_real_child(self):
        self.assertEqual(['EVIDENCE budget=2', 'EVIDENCE stopped=EVENT_BUDGET', 'EVIDENCE cleanup=child-exited'],
                         self.debug('BUDGET'))

    def test_deadline_stops_stalled_real_child(self):
        self.assertEqual(['EVIDENCE stalled', 'EVIDENCE stopped=DEADLINE', 'EVIDENCE cleanup=child-exited'],
                         self.debug('STALL'))

    def test_foreign_session_and_mutation_denials_then_owned_stop(self):
        self.assertEqual(['EVIDENCE policy=foreign-and-mutation-denied', 'EVIDENCE cleanup=child-exited',
                          'EVIDENCE policy=closed-denied'], self.debug('POLICY'))


# Exact independent named inventory; a skipped or missing case never counts as success.
EXPECTED = {
    'test_stream_breakpoint_reads_actual_scale_values',
    'test_stream_regression_without_debugger',
    'test_method_entry_reads_real_direct_reflective_proxy_stacks',
    'test_real_separate_jar_required_for_library_execution',
    'test_suspend_none_library_event_without_frame_access',
    'test_dependent_breakpoint_one_shot_same_thread_and_path',
    'test_race_observes_both_missing_checks_under_thread_suspend',
    'test_race_regression_without_debugger_or_timing_luck',
    'test_step_over_captures_before_after_and_cleans_up',
    'test_absent_debug_information_is_unknown_not_invented_evidence',
    'test_event_budget_stops_real_child',
    'test_deadline_stops_stalled_real_child',
    'test_foreign_session_and_mutation_denials_then_owned_stop',
}


if __name__ == '__main__':
    suite = unittest.defaultTestLoader.loadTestsFromTestCase(RuntimeTest)
    observed = [test._testMethodName for test in suite]
    if len(observed) != len(EXPECTED) or set(observed) != EXPECTED:
        raise SystemExit('debugger contract inventory mismatch')
    result = unittest.TextTestRunner(verbosity=2).run(suite)
    if (not result.wasSuccessful() or result.testsRun != len(EXPECTED)
            or result.skipped or result.expectedFailures or result.unexpectedSuccesses):
        raise SystemExit('debugger evidence missing or failed')
    print('AI_S46_NAMED_CONTRACTS_PASS', result.testsRun)
