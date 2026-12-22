package com.careercopilot.career_copilot_backend.apply;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** The SSRF guard: internal addresses and odd schemes are refused before any request is made. */
class JobPostingFetcherTest {

    @Test
    void refusesInternalAddressesAndOtherSchemes() {
        for (String url : new String[]{"http://169.254.169.254/latest/meta-data/", "http://localhost:8000/sessions",
                "http://10.0.0.5/", "http://192.168.1.1/", "http://[::1]/", "file:///etc/passwd", "ftp://example.com/"}) {
            assertThatThrownBy(() -> JobPostingFetcher.checkedUri(url)).as(url)
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void htmlBecomesReadableText() {
        String text = JobPostingFetcher.toText("<html><script>evil()</script><h1>Engineer</h1><p>Java &amp; AWS</p></html>");
        assertThat(text).isEqualTo("Engineer\nJava & AWS");
    }
}
