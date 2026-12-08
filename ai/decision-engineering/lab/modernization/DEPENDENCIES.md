# DEPENDENCIES — inventory template

The actual resolved graph is emitted to migration-plan.json and *-inventory.json, not inferred from this file.

Expected internal edges: claims-app → shared; audit-app → shared. Shared must publish a separately versioned Jakarta artifact before consumer migration. Maven parent/BOM is dependency management, not equivalent to an application runtime edge.

Track artifact GAV, scope, source/reference, API package, runtime/JDK, consumer, owner, blocker, required validation and old/new release compatibility. External consumers, runtime plugins, generated code, XML and reflective usages need separate discovery. Missing program/copybook, dynamic CALL or cycle is an unresolved question, not an invented dependency or silently removed edge.
