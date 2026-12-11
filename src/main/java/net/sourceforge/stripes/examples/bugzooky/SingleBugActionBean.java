package net.sourceforge.stripes.examples.bugzooky;

import java.io.IOException;
import java.io.InputStream;

import net.sourceforge.stripes.action.DefaultHandler;
import net.sourceforge.stripes.action.DontValidate;
import net.sourceforge.stripes.action.FileBean;
import net.sourceforge.stripes.action.ForwardResolution;
import net.sourceforge.stripes.action.RedirectResolution;
import net.sourceforge.stripes.action.Resolution;
import net.sourceforge.stripes.action.UrlBinding;
import com.legacytonew.bugzooky.bugs.domain.Attachment;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.application.BugService;
import net.sourceforge.stripes.integration.spring.SpringBean;
import net.sourceforge.stripes.validation.PercentageTypeConverter;
import net.sourceforge.stripes.validation.Validate;
import net.sourceforge.stripes.validation.ValidateNestedProperties;

/**
 * ActionBean that provides method for editing a single bug in detail. Includes an
 * event for pre-populating the ActionBean on the way in to an edit screen, and a
 * single event for saving an existing or new bug.  Uses a FileBean property to
 * support the uploading of a File concurrent with other edits.
 *
 * @author Tim Fennell
 */
@UrlBinding( "/bugzooky/SingleBug.action" )
public class SingleBugActionBean extends BugzookyActionBean {
    @SpringBean
    private BugService bugService;

    @ValidateNestedProperties({
        @Validate(field="shortDescription", required=true),
        @Validate(field="longDescription", required=true),
        @Validate(field="percentComplete", minvalue=0, maxvalue=1,
                  converter=PercentageTypeConverter.class)
    })
    private Bug bug;
    private FileBean newAttachment;

    public Bug getBug() { return bug; }
    public void setBug(Bug bug) { this.bug = bug; }

    public FileBean getNewAttachment() { return newAttachment; }
    public void setNewAttachment(FileBean newAttachment) { this.newAttachment = newAttachment; }

    /**
     * Loads a bug on to the form ready for editing. W3.S5: the form is a Spring MVC page at this same
     * address, so only a POST naming no event gets here; it is shown that page, as before.
     */
    @DefaultHandler
    @DontValidate
    public Resolution view() {
        return new ForwardResolution("/bugzooky/SingleBug.action");
    }

    /** Saves (or updates) a bug, and then returns the user to the bug list. */
    public Resolution save() throws IOException {
        Bug bug = getBug();
        Attachment attachment = null;
        if (this.newAttachment != null) {
            attachment = new Attachment();
            attachment.setName(this.newAttachment.getFileName());
            attachment.setSize(this.newAttachment.getSize());
            attachment.setContentType(this.newAttachment.getContentType());

            byte[] data = new byte[(int) this.newAttachment.getSize()];
            InputStream in = this.newAttachment.getInputStream();
            in.read(data);
            attachment.setData(data);
        }

        // Adds the attachment, sets the open date for new bugs, and saves
        bugService.save(bug, attachment);

        return new RedirectResolution("/bugzooky/BugList.action") /* W3.S4: now a Spring MVC page */;
    }

    /** Saves or updates a bug, and then returns to the edit page to add another just like it. */
    public Resolution saveAndAgain() throws IOException {
        save();
        return new RedirectResolution(getClass()).addParameter("bug", getBug());
    }
}
