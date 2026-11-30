package bg.hristomanov.education.springauditfields;

import jakarta.persistence.*;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

@Entity
@Table(name="spring_stamp_task")
@EntityListeners(AuditingEntityListener.class)
public class SpringStampedTask {
    @Id private Long id;
    @Column(nullable=false) private String title;
    @CreatedBy @Column(nullable=false,updatable=false,length=64) private String createdBy;
    @CreatedDate @Column(nullable=false,updatable=false) private Instant createdAt;
    @LastModifiedBy @Column(nullable=false,length=64) private String modifiedBy;
    @LastModifiedDate @Column(nullable=false) private Instant modifiedAt;

    protected SpringStampedTask() {}
    public SpringStampedTask(long id,String title) { this.id=id; this.title=title; }
    public String getTitle() { return title; }
    public void rename(String title) { this.title=title; }
    public String getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public String getModifiedBy() { return modifiedBy; }
    public Instant getModifiedAt() { return modifiedAt; }
}
