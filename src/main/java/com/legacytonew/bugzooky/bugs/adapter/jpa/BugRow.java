package com.legacytonew.bugzooky.bugs.adapter.jpa;

import com.legacytonew.bugzooky.bugs.application.port.AttachmentStore;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.bugs.domain.Status;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.OptimisticLock;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * A row of the {@code bug} table (W5.S2): the component and owner by id, which {@link JpaBugRepository}
 * turns back into the stored component and person, so a rename shows on every bug.
 */
@Entity
@Table(name = "bug")
public class BugRow {

    @Id
    private Integer id;

    /** Checked and counted up by Hibernate on every save (W5.S5, DEV-036). */
    @Version
    private Integer version;

    @Column(name = "open_date")
    private Date openDate;

    @Column(name = "short_description")
    private String shortDescription;

    @Column(name = "long_description")
    private String longDescription;

    @Column(name = "component_id")
    private Integer componentId;

    @Enumerated(EnumType.STRING)
    private Priority priority;

    @Enumerated(EnumType.STRING)
    private Status status;

    @Column(name = "owner_id")
    private Integer ownerId;

    @Column(name = "due_date")
    private Date dueDate;

    @Column(name = "percent_complete")
    private Float percentComplete;

    /**
     * Set after the save, only when the save changed the row (W19.S1): left out of the version, so setting
     * it doesn't count as another change.
     */
    @Column(name = "updated_date")
    @OptimisticLock(excluded = true)
    private Date updatedDate;

    @Column(name = "reporter_id")
    private Integer reporterId;

    @ElementCollection
    @CollectionTable(name = "attachment", joinColumns = @JoinColumn(name = "bug_id"))
    @OrderColumn(name = "position")
    private List<AttachmentValue> attachments = new ArrayList<>();

    protected BugRow() {
    }

    /** The row for this bug, at this version: null for a new row. */
    static BugRow of(Bug bug, Integer version) {
        BugRow row = new BugRow();
        row.id = bug.getId();
        row.version = version;
        row.openDate = bug.getOpenDate();
        row.shortDescription = bug.getShortDescription();
        row.longDescription = bug.getLongDescription();
        row.componentId = bug.getComponent() == null ? null : bug.getComponent().getId();
        row.priority = bug.getPriority();
        row.status = bug.getStatus();
        row.ownerId = bug.getOwner() == null ? null : bug.getOwner().getId();
        row.dueDate = bug.getDueDate();
        row.percentComplete = bug.getPercentComplete();
        row.updatedDate = bug.getUpdatedDate();
        row.reporterId = bug.getReporter() == null ? null : bug.getReporter().getId();
        bug.getAttachments().forEach(a -> row.attachments.add(AttachmentValue.of(a)));
        return row;
    }

    Integer version() {
        return version;
    }

    Integer componentId() {
        return componentId;
    }

    Integer ownerId() {
        return ownerId;
    }

    Integer reporterId() {
        return reporterId;
    }

    Date openDate() {
        return openDate;
    }

    void changedAt(Date when) {
        updatedDate = when;
    }

    /** The bug without its component and owner, which the repository looks up; files read lazily. */
    Bug toBug(AttachmentStore store) {
        Bug bug = new Bug();
        bug.setId(id);
        bug.setVersion(version);
        bug.setOpenDate(openDate == null ? null : new Date(openDate.getTime()));
        bug.setShortDescription(shortDescription);
        bug.setLongDescription(longDescription);
        bug.setPriority(priority);
        bug.setStatus(status);
        bug.setDueDate(dueDate == null ? null : new Date(dueDate.getTime()));
        bug.setPercentComplete(percentComplete);
        bug.setUpdatedDate(updatedDate == null ? null : new Date(updatedDate.getTime()));
        for (int position = 0; position < attachments.size(); position++) {
            bug.addAttachment(attachments.get(position).toAttachment(store, id, position));
        }
        return bug;
    }
}
