package com.legacytonew.bugzooky.web.mvc.bugs;

import java.util.Date;
import java.util.List;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;

import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.Priority;
import com.legacytonew.bugzooky.bugs.domain.Status;
import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.people.domain.Person;
import com.legacytonew.bugzooky.web.mvc.convert.Percent;

/**
 * The fields of a bug that the form can change, and nothing else: the id, the open date and the
 * attachments can't be set by a post (BUG-038). A save binds the post to one of these, copied from the
 * stored bug, and copies it back only when the post is valid (DEV-013, BUG-023). Its rules are Bean
 * Validation constraints with Stripes' messages (W4.S3); {@link BugSave} checks them.
 */
public class BugForm {

    /** The property names, as the form names them after {@code bug.}. */
    static final List<String> PROPERTIES = List.of("component", "owner", "priority", "status", "dueDate", "percentComplete",
            "shortDescription", "longDescription");

    private Component component;
    private Person owner;
    private Priority priority;
    private Status status;
    private Date dueDate;
    @Percent
    @DecimalMin(value = "0", message = PERCENT_RANGE)
    @DecimalMax(value = "1", message = PERCENT_RANGE)
    private Float percentComplete;
    @NotBlank(message = "Short Description is a required field")
    private String shortDescription;
    @NotBlank(message = "Long Description is a required field")
    private String longDescription;

    private static final String PERCENT_RANGE = "Percent Complete must be a number between 0 and 100";

    /** The bug's current values, or none for a new bug. */
    static BugForm of(Bug bug) {
        BugForm form = new BugForm();
        if (bug != null) {
            form.component = bug.getComponent();
            form.owner = bug.getOwner();
            form.priority = bug.getPriority();
            form.status = bug.getStatus();
            form.dueDate = bug.getDueDate();
            form.percentComplete = bug.getPercentComplete();
            form.shortDescription = bug.getShortDescription();
            form.longDescription = bug.getLongDescription();
        }
        return form;
    }

    void applyTo(Bug bug) {
        bug.setComponent(component);
        bug.setOwner(owner);
        bug.setPriority(priority);
        bug.setStatus(status);
        bug.setDueDate(dueDate);
        bug.setPercentComplete(percentComplete);
        bug.setShortDescription(shortDescription);
        bug.setLongDescription(longDescription);
    }

    public Component getComponent() { return component; }

    public void setComponent(Component component) { this.component = component; }

    public Person getOwner() { return owner; }

    public void setOwner(Person owner) { this.owner = owner; }

    public Priority getPriority() { return priority; }

    public void setPriority(Priority priority) { this.priority = priority; }

    public Status getStatus() { return status; }

    public void setStatus(Status status) { this.status = status; }

    public Date getDueDate() { return dueDate; }

    public void setDueDate(Date dueDate) { this.dueDate = dueDate; }

    public Float getPercentComplete() { return percentComplete; }

    public void setPercentComplete(Float percentComplete) { this.percentComplete = percentComplete; }

    public String getShortDescription() { return shortDescription; }

    public void setShortDescription(String shortDescription) { this.shortDescription = shortDescription; }

    public String getLongDescription() { return longDescription; }

    public void setLongDescription(String longDescription) { this.longDescription = longDescription; }
}
