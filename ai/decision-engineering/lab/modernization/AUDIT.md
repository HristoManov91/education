# AUDIT — independent evidence and exception template

Log phase, input and output hashes, command/version, exit code, expected-negative reason, actual artifact and test names. Record deviations separately with owner approval. Do not log secrets or PII. The fixture stores audit.json, patch, dependency inventories, PG version, Surefire reports, parity receipts and Git bundle; inspect failures before retry. No change to a frozen oracle to make migration green. Record rollback limits explicitly: code revert, compatible read, data restore or compensation are distinct.
