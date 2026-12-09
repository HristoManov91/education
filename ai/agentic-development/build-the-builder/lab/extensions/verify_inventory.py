"""Require an explicit independent inventory, no skipped/empty test success."""
import sys
import unittest

EXPECTED = {
    "contracts": {
        "test_catalog.CatalogTest": (
            "test_metadata_discovery_and_jit_fetch_are_observed_over_http",
            "test_cache_offline_and_wrong_origin_are_distinct",
            "test_changed_bytes_and_updated_catalog_require_new_approval",
            "test_actual_local_files_and_symlink_are_checked",
            "test_redirect_is_not_followed_and_oversize_is_denied",
            "test_invalid_schema_paths_and_duplicate_names_fail_discovery",
            "test_frontmatter_mismatch_and_archive_do_not_activate",
            "test_failed_refresh_does_not_leave_stale_activation_authority",
            "test_utf8_pages_reassemble_without_truncation_or_overbudget",
            "test_runtime_changes_trigger_exact_regression_receipts",
        ),
        "test_plugins.PluginTest": (
            "test_exact_upstream_schema_blobs_and_local_validation",
            "test_authoring_strict_and_runtime_unknown_fields_are_distinct",
            "test_bad_core_manifest_rejects_all_components",
            "test_fixed_skill_locations_and_invalid_skill_isolated",
            "test_mcp_envelope_and_per_server_failure_boundaries",
            "test_placeholder_expansion_is_field_specific_and_single_pass",
            "test_path_containment_and_symlink_are_checked_without_launch",
            "test_remote_endpoint_and_headers_have_separate_semantic_checks",
            "test_missing_optional_components_and_linked_manifest",
            "test_checked_in_example_package_is_valid_and_inert",
        ),
        "test_plans.PlanTest": (
            "test_valid_dynamic_plan_is_bounded_and_scope_isolated",
            "test_worker_count_depth_and_duplicate_identity_denied",
            "test_cycles_and_unknown_references_denied",
            "test_delegation_cannot_expand_parent_or_global_grant",
            "test_write_overlap_rejected_even_when_dependencies_exist",
        ),
        "test_sidecar.SidecarTest": (
            "test_real_child_ready_and_owned_cleanup",
            "test_actual_bidirectional_http_messages_and_session_isolation",
            "test_session_role_and_origin_are_independent_authorization_checks",
            "test_exact_payload_and_bounded_body_have_no_effect",
            "test_duplicate_retry_conflict_and_queue_limit_are_observed",
            "test_concurrent_retries_are_idempotent_within_one_session",
            "test_client_rejects_noncanonical_origin_before_network",
            "test_crash_recovery_reissues_grants_and_does_not_replay_messages",
            "test_restart_budget_exhaustion_and_no_recovery_while_running",
        ),
    },
    "browser": {
        "test_browser.BrowserTest": (
            "test_actual_panel_sends_note_and_receives_agent_diagnostics_as_text",
            "test_browser_foreign_session_denied_even_with_valid_other_grant",
        ),
    },
}


def flatten(suite):
    for test in suite:
        if isinstance(test, unittest.TestSuite):
            yield from flatten(test)
        else:
            yield test.id()


def main():
    group = EXPECTED[sys.argv[1]]
    names = {prefix + "." + method for prefix, methods in group.items() for method in methods}
    suite = unittest.defaultTestLoader.loadTestsFromNames(sorted(names))
    actual = list(flatten(suite))
    if len(actual) != len(names) or set(actual) != names:
        raise SystemExit("test inventory mismatch")
    result = unittest.TextTestRunner(verbosity=2).run(suite)
    if not result.wasSuccessful() or result.testsRun != len(names) or result.skipped or result.expectedFailures:
        raise SystemExit("missing or failed evidence")
    print("AI_S43_NAMED_CONTRACTS_PASS", sys.argv[1], len(names))


if __name__ == "__main__":
    main()
