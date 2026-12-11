package com.legacytonew.bugzooky.web.mvc.bugs;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The download's Content-Disposition (DEV-012): what each kind of name becomes. */
class ContentDispositionTest {

    @ParameterizedTest
    @CsvSource(delimiterString = "->", value = {
        "hello.txt                  -> attachment;filename=\"hello.txt\"",
        "a b;c,d=e(f)[g]{h}@i'j~k!.x -> attachment;filename=\"a b;c,d=e(f)[g]{h}@i'j~k!.x\"",
        "say \"hi\".txt             -> attachment;filename=\"say _hi_.txt\";filename*=UTF-8''say%20%22hi%22.txt",
        "100%.txt                   -> attachment;filename=\"100_.txt\";filename*=UTF-8''100%25.txt",
        "a\\b.txt                   -> attachment;filename=\"a_b.txt\";filename*=UTF-8''a%5Cb.txt",
        "café.txt                   -> attachment;filename=\"caf_.txt\";filename*=UTF-8''caf%C3%A9.txt",
        "日本.txt                    -> attachment;filename=\"__.txt\";filename*=UTF-8''%E6%97%A5%E6%9C%AC.txt",
        "😀.txt                      -> attachment;filename=\"_.txt\";filename*=UTF-8''%F0%9F%98%80.txt",
        "#$&+-.^_`|~!.txt           -> attachment;filename=\"#$&+-.^_`|~!.txt\"",
    })
    void eachNameIsSentSoTheBrowserGetsItExactly(String name, String header) {
        assertThat(AttachmentController.contentDisposition(name.strip())).isEqualTo(header.strip());
    }

    @Test
    void attrCharsGoUnencodedAndOthersArePercentEncoded() {
        assertThat(AttachmentController.contentDisposition("é#$&+-.^_`|~!azAZ09 ()*,/:;<=>?@[]{}'"))
                .endsWith("filename*=UTF-8''%C3%A9#$&+-.^_`|~!azAZ09%20%28%29%2A%2C%2F%3A%3B%3C%3D%3E%3F%40%5B%5D%7B%7D%27");
    }

    @Test
    void controlCharactersCannotBreakTheHeader() {
        assertThat(AttachmentController.contentDisposition("a\r\nSet-Cookie: x=1\t.txt"))
                .isEqualTo("attachment;filename=\"a__Set-Cookie: x=1_.txt\";filename*=UTF-8''a%0D%0ASet-Cookie%3A%20x%3D1%09.txt");
        assertThat(AttachmentController.contentDisposition("del\u007f.txt")).contains("filename=\"del_.txt\"", "del%7F.txt");
    }

    @Test
    void anEmptyNameIsStillQuotedAndNoNameIsJustAnAttachment() {
        assertThat(AttachmentController.contentDisposition("")).isEqualTo("attachment;filename=\"\"");
        assertThat(AttachmentController.contentDisposition(null)).isEqualTo("attachment");
    }
}
