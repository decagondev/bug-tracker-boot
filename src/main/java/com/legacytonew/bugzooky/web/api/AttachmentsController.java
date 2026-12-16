package com.legacytonew.bugzooky.web.api;

import com.legacytonew.bugzooky.bugs.application.BugService;
import com.legacytonew.bugzooky.bugs.application.HistoryService;
import com.legacytonew.bugzooky.people.application.PersonService;
import com.legacytonew.bugzooky.web.security.Logins;
import com.legacytonew.bugzooky.bugs.domain.Attachment;
import com.legacytonew.bugzooky.bugs.domain.Bug;
import com.legacytonew.bugzooky.web.download.DownloadNames;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/**
 * A bug's attachments (W6.S6). A file is added as the multipart part {@code file} and is appended to the
 * bug's list, as the bug form's upload does (BHV-028); only the attachment changes. A download sends the
 * exact bytes with the stored content type, and names the file so every name survives and the file is saved,
 * never shown (DEV-012). Files are only ever added (ADR-006).
 */
@RestController
@RequestMapping(ApiPaths.BASE + "/bugs/{id}/attachments")
@Tag(name = "Attachments", description = "Adding a file to a bug, and downloading it")
class AttachmentsController {

    /** What a file sent without a content type is stored as. */
    static final String UNKNOWN_TYPE = MediaType.APPLICATION_OCTET_STREAM_VALUE;

    private final BugService bugs;
    private final HistoryService history;
    private final PersonService people;

    AttachmentsController(BugService bugs, HistoryService history, PersonService people) {
        this.bugs = bugs;
        this.history = history;
        this.people = people;
    }

    /** Adds the file to the bug: 201, the download's address, and the attachment. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED) // ResponseEntity.created answers it; this tells the contract
    ResponseEntity<AttachmentDto> add(@PathVariable int id, @RequestPart(name = "file", required = false) MultipartFile file,
            HttpServletRequest request) throws IOException {
        Bug bug = bugs.find(id).orElseThrow(() -> notFound("No bug has id " + id + "."));
        if (file == null || file.getOriginalFilename() == null || file.getOriginalFilename().isBlank()) {
            throw new InvalidInputException(List.of(new InvalidInputException.FieldError("file",
                    "is required: send the file as the multipart part \"file\", with its name")));
        }
        Attachment attachment = new Attachment();
        attachment.setName(file.getOriginalFilename());
        attachment.setData(file.getBytes());
        attachment.setSize(attachment.getData().length);
        String type = file.getContentType();
        attachment.setContentType(type == null || type.isBlank() ? UNKNOWN_TYPE : type);
        Bug saved = bugs.save(bug, attachment);
        history.recordAttachment(id, attachment.getName(), Logins.current().map(people::asStored).orElse(null));
        int index = saved.getAttachments().size() - 1;
        return ResponseEntity.created(URI.create(request.getContextPath() + ApiPaths.BASE + "/bugs/" + id + "/attachments/" + index))
                .body(AttachmentDto.of(index, attachment));
    }

    /** The file itself. */
    @GetMapping("/{index}")
    ResponseEntity<byte[]> download(@PathVariable int id, @PathVariable int index) {
        Attachment attachment = bugs.find(id).flatMap(bug -> bugs.attachment(bug, index))
                .orElseThrow(() -> notFound("Bug " + id + " has no attachment " + index + "."));
        return ResponseEntity.ok()
                .contentType(mediaType(attachment.getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, DownloadNames.contentDisposition(attachment.getName()))
                .body(attachment.getData());
    }

    private static MediaType mediaType(String stored) {
        try {
            return MediaType.parseMediaType(stored);
        } catch (InvalidMediaTypeException e) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    private static ResponseStatusException notFound(String detail) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, detail);
    }
}
