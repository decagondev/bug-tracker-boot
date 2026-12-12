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

    @ElementCollection
    @CollectionTable(name = "attachment", joinColumns = @JoinColumn(name = "bug_id"))
    @OrderColumn(name = "position")
    private List<AttachmentValue> attachments = new ArrayList<>();

    protected BugRow() {
    }

    static BugRow of(Bug bug) {
        BugRow row = new BugRow();
        row.id = bug.getId();
        row.openDate = bug.getOpenDate();
        row.shortDescription = bug.getShortDescription();
        row.longDescription = bug.getLongDescription();
        row.componentId = bug.getComponent() == null ? null : bug.getComponent().getId();
        row.priority = bug.getPriority();
        row.status = bug.getStatus();
        row.ownerId = bug.getOwner() == null ? null : bug.getOwner().getId();
        row.dueDate = bug.getDueDate();
        row.percentComplete = bug.getPercentComplete();
        bug.getAttachments().forEach(a -> row.attachments.add(AttachmentValue.of(a)));
        return row;
    }

    Integer componentId() {
        return componentId;
    }

    Integer ownerId() {
        return ownerId;
    }

    /** The bug without its component and owner, which the repository looks up; files read lazily. */
    Bug toBug(AttachmentStore store) {
        Bug bug = new Bug();
        bug.setId(id);
        bug.setOpenDate(openDate == null ? null : new Date(openDate.getTime()));
        bug.setShortDescription(shortDescription);
        bug.setLongDescription(longDescription);
        bug.setPriority(priority);
        bug.setStatus(status);
        bug.setDueDate(dueDate == null ? null : new Date(dueDate.getTime()));
        bug.setPercentComplete(percentComplete);
        for (int position = 0; position < attachments.size(); position++) {
            bug.addAttachment(attachments.get(position).toAttachment(store, id, position));
        }
        return bug;
    }
}
