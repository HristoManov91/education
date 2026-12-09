"""Conservative admission of a proposed swarm, not an actual agent scheduler."""
from dataclasses import dataclass
from catalog import require


@dataclass(frozen=True)
class Worker:
    id: str
    parent: str | None
    dependencies: tuple
    grants: frozenset
    context: frozenset
    writes: frozenset

    def __post_init__(self):
        require(isinstance(self.id, str) and self.id.strip(), "worker identity")
        object.__setattr__(self, "dependencies", tuple(self.dependencies))
        for field in ("grants", "context", "writes"):
            object.__setattr__(self, field, frozenset(getattr(self, field)))
        require(self.writes <= self.grants and self.context <= self.grants,
                "worker scope outside grant")


def admit_plan(workers, *, max_workers, max_depth, approved):
    workers = tuple(workers)
    approved = frozenset(approved)
    require(type(max_workers) is int and max_workers > 0 and
            type(max_depth) is int and max_depth > 0, "invalid budget")
    require(0 < len(workers) <= max_workers, "worker budget exceeded")
    by = {w.id: w for w in workers}
    require(len(by) == len(workers), "duplicate worker")
    occupied = set()
    for w in workers:
        require(w.grants <= approved, "task grant outside approved scope")
        require(w.parent is None or w.parent in by and w.parent != w.id, "invalid parent")
        require(len(w.dependencies) == len(set(w.dependencies))
                and set(w.dependencies) <= set(by) - {w.id}, "invalid dependencies")
        if w.parent is not None:
            require(w.grants <= by[w.parent].grants, "delegated grant escalates privilege")
        # Narrow policy: globally disjoint write scopes, even for serial tasks.
        require(not occupied & w.writes, "overlapping writes")
        occupied.update(w.writes)

    def visit(id, active, done):
        require(id not in active, "dependency cycle")
        if id in done:
            return
        active.add(id)
        for dep in by[id].dependencies:
            visit(dep, active, done)
        active.remove(id)
        done.add(id)

    done = set()
    for w in workers:
        visit(w.id, set(), done)
        chain = {w.id}
        current = w
        while current.parent is not None:
            require(current.parent not in chain, "parent cycle")
            chain.add(current.parent)
            current = by[current.parent]
        require(len(chain) <= max_depth, "delegation depth exceeded")
    return tuple(sorted(by))
