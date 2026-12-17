package com.legacytonew.bugzooky.bugs.application;

import java.time.Clock;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import com.legacytonew.bugzooky.bugs.application.port.BugRepository;
import com.legacytonew.bugzooky.bugs.domain.Attachment;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.bugs.domain.ConcurrentEditException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The bugs module's public face: listing, the single and bulk saves, and attachment downloads. */
@Service
public class BugService {

    private final BugRepository bugs;
    private final Clock clock;

    public BugService(BugRepository bugs, Clock clock) {
        this.bugs = bugs;
        this.clock = clock;
    }

    /** Every bug, sorted by id. */
    public List<Bug> findAll() {
        return bugs.findAll();
    }

    /** The API's bug list: one page of the bugs this search matches (W6.S3). */
    public BugPage search(BugSearch search) {
        return search.apply(bugs.findAll());
    }

    /** Every bug the search matches, in its order (W20.S4). */
    public List<Bug> searchAll(BugSearch search) {
        return search.matching(bugs.findAll());
    }

    public Optional<Bug> find(int id) {
        return bugs.findById(id);
    }

    /**
     * Refuses a save from a form that showed an older version of this bug than the stored one: someone
     * else saved it in between (W5.S5, DEV-036). A form that sent no version, or a new bug, isn't checked.
     */
    public void checkUnchanged(Bug stored, Integer formVersion) {
        if (stored != null && formVersion != null && !formVersion.equals(stored.getVersion())) {
            throw new ConcurrentEditException(stored.getId());
        }
    }

    /**
     * The single-bug form's save: adds the uploaded file, if any, gives a new bug today's open date
     * (a bug that has one keeps it), and saves (a new bug gets the next id): BHV-026 and BHV-028. Returns
     * the bug.
     */
    public Bug save(Bug bug, Attachment newAttachment) {
        if (newAttachment != null) {
            bug.addAttachment(newAttachment);
        }
        if (bug.getOpenDate() == null) {
            bug.setOpenDate(Date.from(clock.instant()));
        }
        return bugs.save(bug);
    }

    /**
     * The bulk form's save: saves each bug as it is. Unlike the single form it sets no open date, so a
     * bug added here has none (BHV-036: the list shows a blank open date). One transaction (W6.S5): a bug
     * that someone else saved since it was read stops the whole save, the rows before it included.
     */
    @Transactional
    public void saveAll(Collection<Bug> changed) {
        changed.forEach(bugs::save);
    }

    /**
     * The attachment at this position on the bug, for download; none for a position the bug doesn't
     * have (the download answers 404, DEV-002; the original failed with a 500).
     */
    public Optional<Attachment> attachment(Bug bug, int index) {
        List<Attachment> attachments = bug.getAttachments();
        return index >= 0 && index < attachments.size() ? Optional.of(attachments.get(index)) : Optional.empty();
    }
}
