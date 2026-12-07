package bg.hristomanov.education.nlq;

import java.time.LocalDate;
import java.util.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.*;
import org.hibernate.Session;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.support.TransactionTemplate;
import com.querydsl.core.types.dsl.*;
import com.querydsl.jpa.impl.JPAQueryFactory;
import static bg.hristomanov.education.nlq.FilterDsl.*;
import static bg.hristomanov.education.nlq.SearchSession.*;

public final class QueryEngine implements Reader {
    private final EntityManager em;
    private final TransactionTemplate tx;
    private static final QCustomer C=QCustomer.customer;
    public QueryEngine(EntityManager em,TransactionTemplate tx){this.em=em;this.tx=tx;}
    @Override public Page read(Actor actor,Plan plan,Engine engine,long after,int size){
        Objects.requireNonNull(actor);Objects.requireNonNull(plan);Objects.requireNonNull(engine);
        require(after>=0&&size>=1&&size<=20,"Page limit");
        return Objects.requireNonNull(tx.execute(status->{
            // PG-specific local setting. Role has SELECT only independently of this hint.
            em.unwrap(Session.class).doWork(conn->{try(var st=conn.createStatement()){st.execute("SET LOCAL statement_timeout = '2000ms'");}});
            List<Long> ids=engine==Engine.SPECIFICATION?spec(actor,plan,after,size+1):dsl(actor,plan,after,size+1);
            if(ids.size()>size)return new Page(ids.subList(0,size),ids.get(size-1));
            return new Page(ids,null);
        }));
    }
    private List<Long> spec(Actor actor,Plan plan,long after,int limit){
        var cb=em.getCriteriaBuilder();var query=cb.createQuery(Long.class);var root=query.from(Customer.class);
        Specification<Customer> scope=(r,q,b)->b.and(b.equal(r.get("tenant"),actor.tenant()),b.equal(r.get("owner"),actor.owner()),b.gt(r.<Long>get("id"),after));
        Specification<Customer> filter=(r,q,b)->{
            if(plan.groups().isEmpty())return b.conjunction();
            var groups=new ArrayList<Predicate>();
            for(var group:plan.groups())groups.add(b.and(group.stream().map(c->criteria(r,b,c)).toArray(Predicate[]::new)));
            return b.or(groups.toArray(Predicate[]::new));
        };
        query.select(root.get("id")).where(scope.and(filter).toPredicate(root,query,cb)).orderBy(cb.asc(root.get("id")));
        return em.createQuery(query).setMaxResults(limit).setHint("jakarta.persistence.query.timeout",2000).getResultList();
    }
    private static Predicate criteria(Root<Customer> r,CriteriaBuilder b,Condition c){
        return switch(c){
            case TextCondition t->{
                Path<String> path=r.get(t.field()==Field.CITY?"city":"company");Expression<String> v=b.lower(path);
                Predicate pred=switch(t.op()){
                    case EQ->b.equal(v,t.values().getFirst());case IN->v.in(t.values());
                    case CONTAINS,STARTS_WITH,ENDS_WITH->b.like(v,likePattern(t),'!');
                    default->throw new IllegalArgumentException();
                };yield b.and(b.isNotNull(path),t.negate()?b.not(pred):pred);
            }
            case NumberCondition n->{
                Path<Long> v=r.get("revenueCents");Long a=n.values().getFirst();
                Predicate pred=switch(n.op()){
                    case EQ->b.equal(v,a);case GT->b.greaterThan(v,a);case GTE->b.greaterThanOrEqualTo(v,a);
                    case LT->b.lessThan(v,a);case LTE->b.lessThanOrEqualTo(v,a);case BETWEEN->b.between(v,a,n.values().get(1));default->throw new IllegalArgumentException();
                };yield b.and(b.isNotNull(v),n.negate()?b.not(pred):pred);
            }
            case DateCondition d->{
                Path<LocalDate> v=r.get("lastOrder");LocalDate a=d.values().getFirst();
                Predicate pred=switch(d.op()){
                    case EQ->b.equal(v,a);case GT->b.greaterThan(v,a);case GTE->b.greaterThanOrEqualTo(v,a);
                    case LT->b.lessThan(v,a);case LTE->b.lessThanOrEqualTo(v,a);
                    case RANGE->b.and(b.greaterThanOrEqualTo(v,a),b.lessThan(v,d.values().get(1)));default->throw new IllegalArgumentException();
                };yield b.and(b.isNotNull(v),d.negate()?b.not(pred):pred);
            }
            case NullCondition n->{Path<?> v=r.get(n.field()==Field.CITY?"city":"lastOrder");yield n.isNull()?b.isNull(v):b.isNotNull(v);}
        };
    }
    private List<Long> dsl(Actor actor,Plan plan,long after,int limit){
        BooleanExpression scope=C.tenant.eq(actor.tenant()).and(C.owner.eq(actor.owner())).and(C.id.gt(after));
        com.querydsl.core.BooleanBuilder filter=new com.querydsl.core.BooleanBuilder();
        for(var group:plan.groups()){
            com.querydsl.core.BooleanBuilder g=new com.querydsl.core.BooleanBuilder();
            for(var c:group)g.and(expression(c));filter.or(g);
        }
        var query=new JPAQueryFactory(em).select(C.id).from(C).where(scope);
        if(filter.hasValue())query.where(filter);
        return query.orderBy(C.id.asc()).limit(limit).setHint("jakarta.persistence.query.timeout",2000).fetch();
    }
    private static BooleanExpression expression(Condition c){
        return switch(c){
            case TextCondition t->{
                StringPath path=t.field()==Field.CITY?C.city:C.company;StringExpression v=path.lower();
                BooleanExpression pred=switch(t.op()){
                    case EQ->v.eq(t.values().getFirst());case IN->v.in(t.values());
                    case CONTAINS,STARTS_WITH,ENDS_WITH->v.like(likePattern(t),'!');default->throw new IllegalArgumentException();
                };yield path.isNotNull().and(t.negate()?pred.not():pred);
            }
            case NumberCondition n->{
                var v=C.revenueCents;Long a=n.values().getFirst();
                BooleanExpression pred=switch(n.op()){
                    case EQ->v.eq(a);case GT->v.gt(a);case GTE->v.goe(a);case LT->v.lt(a);case LTE->v.loe(a);
                    case BETWEEN->v.between(a,n.values().get(1));default->throw new IllegalArgumentException();
                };yield v.isNotNull().and(n.negate()?pred.not():pred);
            }
            case DateCondition d->{
                var v=C.lastOrder;LocalDate a=d.values().getFirst();
                BooleanExpression pred=switch(d.op()){
                    case EQ->v.eq(a);case GT->v.gt(a);case GTE->v.goe(a);case LT->v.lt(a);case LTE->v.loe(a);
                    case RANGE->v.goe(a).and(v.lt(d.values().get(1)));default->throw new IllegalArgumentException();
                };yield v.isNotNull().and(d.negate()?pred.not():pred);
            }
            case NullCondition n->n.field()==Field.CITY?(n.isNull()?C.city.isNull():C.city.isNotNull()):(n.isNull()?C.lastOrder.isNull():C.lastOrder.isNotNull());
        };
    }
}
