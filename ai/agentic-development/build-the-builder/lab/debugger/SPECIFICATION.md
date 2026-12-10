# Independent contracts — AI-S46

| ID | Contract | Evidence |
| --- | --- | --- |
| DBG-01 | actual line breakpoint reads local BigDecimal representation at the known source marker | stream test |
| DBG-02 | broken and cents-normalized stream outputs differ in ordinary fresh runs | stream regression |
| DBG-03 | actual method entry, direct/reflection/proxy stack paths | method entry test |
| DBG-04 | real separately compiled JAR required; exact missing-class negative control | separate JAR test |
| DBG-05 | actual SUSPEND_NONE event, no frame access; ordinary output agrees | logpoint test |
| DBG-06 | thread-filtered one-shot dependent event, exactly one approved path | dependent test |
| DBG-07 | actual two thread-local missing checks and duplicate outcome | race observation |
| DBG-08 | independently forced interleaving and atomic uniqueness fix, no debugger | race regression |
| DBG-09 | actual step-over before/after, SUSPEND_ALL completion, owned requests removed | step test / all completed scenarios |
| DBG-10 | missing debug information yields explicit stop and owned child cleanup | absent debug info test |
| DBG-11 | actual event cap and elapsed deadline stop owned process | budget / deadline tests |
| DBG-12 | foreign session observe/stop, disallowed operations and stale grant denied; only owned cleanup | session policy test |

Exact named roster in [run_lab.py](run_lab.py) requires 13 successful test methods. Checks source/JAR/bytecode hashes per case; independent no-debug behavior is the regression oracle. The fixture never exposes arbitrary evaluation or attachment. Manual IDE exercise and external containment remain separate. No runtime evidence for a real model, Spring proxy, database, virtual thread or production process.
