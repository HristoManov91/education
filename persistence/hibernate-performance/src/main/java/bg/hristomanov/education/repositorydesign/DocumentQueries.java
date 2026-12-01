package bg.hristomanov.education.repositorydesign;

import java.util.List;

public interface DocumentQueries {
    List<DocumentRow> nextOpenPage(long tenantId,long afterId,int limit);
}
