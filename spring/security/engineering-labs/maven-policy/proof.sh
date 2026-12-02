#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
logs=$(mktemp -d)
trap 'rm -rf "$logs"' EXIT
mvn -B -ntp -Dstyle.color=never validate
expect_rule_failure() {
    rule=$1; shift
    if mvn -B -ntp -Dstyle.color=never "$@" validate >"$logs/result" 2>&1; then
        cat "$logs/result"; echo "Unexpected success: $rule" >&2; exit 1
    fi
    cat "$logs/result"
    grep -Eq "Rule [0-9]+: .*\.$rule failed" "$logs/result"
}
# Range resolution only against normal configured, trusted repositories.
expect_rule_failure BanDynamicVersions '-Dlang.version=[3.17.0,3.17.0]'
expect_rule_failure BannedDependencies -Pdemo-banned
# Offline: never attempt access to the fictitious repository.
expect_rule_failure BannedRepositories -o -Pdemo-repository
echo 'Enforcer: positive build and three named rule failures'
