package com.legacytonew.bugzooky.bugs.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Objects;

import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.domain.Person;

/**
 * A reported bug. It holds its component and owner as objects, like the legacy app: deleting either
 * leaves the bug pointing at the deleted one (BHV-040, BUG-024), and that behaviour is preserved
 * until DEV-015. Dates stay {@code java.util.Date} for now because the legacy pages format them
 * (BUG-019); the move to {@code java.time} comes with the Thymeleaf pages.
 */
public class Bug {

    private Integer id;
    /** How many times it was saved after the first, set by the repository; null before (W5.S5, DEV-036). */
    private Integer version;
    private Date openDate;
    private String shortDescription;
    private String longDescription;
    private Component component;
    private Priority priority;
    private Status status;
    private Person owner;
    private Date dueDate;
    private Float percentComplete;
    /** When a save last changed it, set by the repository (W19.S1, ADR-022). */
    private Date updatedDate;
    /** Who filed it; null for a bug filed before anyone was recorded (W19.S1, ADR-022). */
    private Person reporter;
    private final List<Attachment> attachments = new ArrayList<>();

    public Integer getId() { return id; }

    public void setId(Integer id) { this.id = id; }

    public Integer getVersion() { return version; }

    public void setVersion(Integer version) { this.version = version; }

    public Date getOpenDate() { return openDate; }

    public void setOpenDate(Date openDate) { this.openDate = openDate; }

    public String getShortDescription() { return shortDescription; }

    public void setShortDescription(String shortDescription) { this.shortDescription = shortDescription; }

    public String getLongDescription() { return longDescription; }

    public void setLongDescription(String longDescription) { this.longDescription = longDescription; }

    public Component getComponent() { return component; }

    public void setComponent(Component component) { this.component = component; }

    public Priority getPriority() { return priority; }

    public void setPriority(Priority priority) { this.priority = priority; }

    public Status getStatus() { return status; }

    public void setStatus(Status status) { this.status = status; }

    public Person getOwner() { return owner; }

    public void setOwner(Person owner) { this.owner = owner; }

    public Date getDueDate() { return dueDate; }

    public void setDueDate(Date dueDate) { this.dueDate = dueDate; }

    public Float getPercentComplete() { return percentComplete; }

    public void setPercentComplete(Float percentComplete) { this.percentComplete = percentComplete; }

    public Date getUpdatedDate() { return updatedDate; }

    public void setUpdatedDate(Date updatedDate) { this.updatedDate = updatedDate; }

    public Person getReporter() { return reporter; }

    public void setReporter(Person reporter) { this.reporter = reporter; }

    /** The attachments in the order they were added; read-only (use {@link #addAttachment}). */
    public List<Attachment> getAttachments() { return Collections.unmodifiableList(attachments); }

    public void addAttachment(Attachment attachment) {
        attachments.add(Objects.requireNonNull(attachment));
    }

    /** Same id, or the same object while unsaved. */
    @Override
    public boolean equals(Object o) {
        return o == this || (o instanceof Bug other && id != null && Objects.equals(id, other.id));
    }

    @Override
    public int hashCode() {
        return id == null ? System.identityHashCode(this) : id;
    }

    @Override
    public String toString() {
        return "Bug " + id + " '" + shortDescription + "'";
    }
}
