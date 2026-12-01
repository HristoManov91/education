package bg.hristomanov.education.repositorydesign;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.transaction.annotation.Transactional;

public class DocumentPublicationService {
    private final DesignDocumentRepository documents;
    private final DesignReceiptRepository receipts;
    @PersistenceContext private EntityManager em;

    public DocumentPublicationService(DesignDocumentRepository documents,DesignReceiptRepository receipts) {
        this.documents=documents;
        this.receipts=receipts;
    }

    @Transactional
    public void publish(long tenantId,long id,boolean failAfterFlush) {
        var document=documents.findByIdAndTenantId(id,tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Document unavailable"));
        document.publish(); // Managed dirty checking; no redundant save.
        receipts.persistNew(new DesignReceipt(id,tenantId));
        // Explicit flush only to demonstrate rollback AFTER real DML in the lab.
        em.flush();
        if (failAfterFlush) throw new IllegalStateException("Synthetic failure after flush");
    }
}
