package bg.hristomanov.education.querycontracts;

import org.springframework.data.jpa.domain.Specification;

/** Keep mandatory scope outside the optional search expression. */
final class EntrySearch {
    private EntrySearch() {}

    static Specification<QueryEntry> tenant(long tenant) {
        if(tenant<=0) throw new IllegalArgumentException("Required trusted tenant");
        return (root,query,cb) -> cb.equal(root.get("tenantId"),tenant);
    }

    static Specification<QueryEntry> status(String status) {
        return status==null ? Specification.unrestricted() :
                (root,query,cb) -> cb.equal(root.get("status"),status);
    }

    static Specification<QueryEntry> title(String title) {
        return title==null ? Specification.unrestricted() :
                (root,query,cb) -> cb.equal(root.get("title"),title);
    }

    static Specification<QueryEntry> search(long tenant,String status,String title) {
        return tenant(tenant).and(status(status).or(title(title)));
    }
}
