package bg.hristomanov.education.queryaudit;

import bg.hristomanov.education.queryaudit.QueryExamples.*;
import org.hibernate.Session;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Bounded parent pages and explicit collection assembly. Caller owns the transaction. */
public final class QueryReadModels {
    private QueryReadModels() {}

    private static List<Long> parentPage(Session s, int limit) {
        // Keep this small enough for Oracle 19c's IN limit; no large unbounded list.
        if (limit < 1 || limit > 100) throw new IllegalArgumentException("Expected 1..100 parents");
        return s.createSelectionQuery("select p.id from QueryAuditParent p order by p.id",Long.class)
                .setMaxResults(limit).getResultList();
    }

    public static List<Parent> fetchTwoCollections(Session s, int limit) {
        var ids = parentPage(s,limit);
        if (ids.isEmpty()) return List.of();
        var parents = s.createSelectionQuery("""
                select p from QueryAuditParent p left join fetch p.comments
                where p.id in :ids
                """,Parent.class).setParameterList("ids",ids).getResultList();
        // Same stateful persistence context: Hibernate initializes the second collection
        // on the same managed parent instances, not detached copies.
        s.createSelectionQuery("""
                select p from QueryAuditParent p left join fetch p.labels
                where p.id in :ids
                """,Parent.class).setParameterList("ids",ids).getResultList();
        Map<Long,Parent> byId = new LinkedHashMap<>();
        parents.forEach(p -> byId.put(p.getId(),p));
        // IN does not guarantee order. Fail rather than silently return an incomplete page.
        // For a consistent multi-query snapshot choose an appropriate transaction strategy.
        if (!byId.keySet().containsAll(ids)) throw new IllegalStateException("Parent page changed during load");
        return ids.stream().map(byId::get).toList();
    }

    public static List<ParentRow> commentPage(Session s,int limit) {
        var ids = parentPage(s,limit);
        if (ids.isEmpty()) return List.of();
        List<FlatRow> flat = s.createSelectionQuery("""
                select p.id,p.title,c.id,c.text from QueryAuditParent p
                left join p.comments c where p.id in :ids
                order by p.id,c.id
                """,FlatRow.class).setParameterList("ids",ids).getResultList();
        var page = assemble(flat);
        if (!page.stream().map(ParentRow::id).toList().equals(ids))
            throw new IllegalStateException("Parent page changed during load");
        return page;
    }

    public static List<ParentRow> assemble(List<FlatRow> rows) {
        record Bucket(String title, List<ChildRow> children) {}
        Map<Long,Bucket> grouped = new LinkedHashMap<>();
        for (var row : rows) {
            var bucket = grouped.computeIfAbsent(row.parentId(),
                    ignored -> new Bucket(row.title(),new ArrayList<>()));
            if (!bucket.title().equals(row.title()))
                throw new IllegalArgumentException("Inconsistent parent title");
            // LEFT JOIN contributes a null child ID for an empty collection.
            if (row.childId()!=null) bucket.children().add(new ChildRow(row.childId(),row.label()));
        }
        return grouped.entrySet().stream()
                .map(e -> new ParentRow(e.getKey(),e.getValue().title(),e.getValue().children())).toList();
    }
}
