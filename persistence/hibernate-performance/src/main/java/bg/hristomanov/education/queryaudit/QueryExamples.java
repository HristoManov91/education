package bg.hristomanov.education.queryaudit;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

/** Independent, explicitly registered teaching mappings. No Spring entity scan changes. */
public final class QueryExamples {
    private QueryExamples() {}

    public record Summary(Long id, String title, Long children) {}
    public record FlatRow(Long parentId, String title, Long childId, String label) {}
    public record ChildRow(Long id, String label) {}
    public record ParentRow(Long id, String title, List<ChildRow> children) {
        public ParentRow { children = List.copyOf(children); }
    }
    public record LedgerRow(Long id, Long accountId, Long position, Long balance) {}
    public record Balance(Long accountId, Long balance) {}
    public record TreeRow(Long id, Integer depth) {}
    public record EntityPair(Parent parent, Hit hit) {}

    @Entity(name = "QueryAuditParent")
    @Table(name = "qa_parent")
    @SqlResultSetMapping(name = "qa_summary", classes = @ConstructorResult(
            targetClass = Summary.class, columns = {
            @ColumnResult(name = "parent_id", type = Long.class),
            @ColumnResult(name = "parent_title", type = String.class),
            @ColumnResult(name = "child_count", type = Long.class)
    }))
    public static class Parent {
        @Id private Long id;
        @Column(nullable = false) private String title;
        @Column(nullable = false, unique = true) private String slug;
        @Column(name = "large_payload", nullable = false, length = 2000) private String payload;
        // Intentionally two unindexed bags, not @OrderColumn lists.
        @OneToMany(mappedBy = "parent", cascade = CascadeType.PERSIST)
        private List<Comment> comments = new ArrayList<>();
        @OneToMany(mappedBy = "parent", cascade = CascadeType.PERSIST)
        private List<Label> labels = new ArrayList<>();
        protected Parent() {}
        public Parent(long id, String title, String slug) {
            this.id=id; this.title=title; this.slug=slug; this.payload="large-"+id;
        }
        public void addComment(long id, String text) { comments.add(new Comment(id,this,text)); }
        public void addLabel(long id, String text) { labels.add(new Label(id,this,text)); }
        public Long getId() { return id; }
        public List<Comment> getComments() { return comments; }
        public List<Label> getLabels() { return labels; }
    }

    @Entity(name = "QueryAuditComment")
    @Table(name = "qa_comment")
    public static class Comment {
        @Id private Long id;
        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "parent_id", nullable = false) private Parent parent;
        @Column(name = "label_text", nullable = false) private String text;
        protected Comment() {}
        public Comment(long id, Parent parent, String text) {
            this.id=id; this.parent=parent; this.text=text;
        }
        public Long getId() { return id; }
    }

    @Entity(name = "QueryAuditLabel")
    @Table(name = "qa_label")
    public static class Label {
        @Id private Long id;
        @ManyToOne(fetch = FetchType.LAZY, optional = false)
        @JoinColumn(name = "parent_id", nullable = false) private Parent parent;
        @Column(name = "label_text", nullable = false) private String text;
        protected Label() {}
        public Label(long id, Parent parent, String text) {
            this.id=id; this.parent=parent; this.text=text;
        }
        public Long getId() { return id; }
    }

    @Entity(name = "QueryAuditHit")
    @Table(name = "qa_hit")
    public static class Hit {
        @Id private Long id;
        @Column(nullable = false) private String slug;
        protected Hit() {}
        public Hit(long id, String slug) { this.id=id; this.slug=slug; }
    }

    @Entity(name = "QueryAuditLedger")
    @Table(name = "qa_ledger")
    public static class Ledger {
        @Id private Long id;
        @Column(name = "account_id", nullable = false) private Long accountId;
        @Column(name = "event_order", nullable = false) private int eventOrder;
        @Column(nullable = false) private long amount;
        protected Ledger() {}
        public Ledger(long id,long accountId,int eventOrder,long amount) {
            this.id=id; this.accountId=accountId; this.eventOrder=eventOrder; this.amount=amount;
        }
    }

    @Entity(name = "QueryAuditNode")
    @Table(name = "qa_node")
    public static class Node {
        @Id private Long id;
        @Column(name = "parent_id") private Long parentId;
        protected Node() {}
        public Node(long id, Long parentId) { this.id=id; this.parentId=parentId; }
    }

    public static Class<?>[] entityClasses() {
        return new Class<?>[]{Parent.class,Comment.class,Label.class,Hit.class,Ledger.class,Node.class};
    }
}
