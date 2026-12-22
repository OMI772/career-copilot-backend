package com.careercopilot.career_copilot_backend.apply;

import java.io.IOException;
import java.io.InputStream;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import org.springframework.stereotype.Component;

/**
 * Downloads a job posting page and returns its text.
 *
 * The URL comes from the user or the LLM, so this is a classic SSRF risk: on
 * AWS, http://169.254.169.254 would hand out the task's credentials. We only
 * allow http(s) to public addresses, never follow redirects, and cap size and time.
 */
@Component
public class JobPostingFetcher {

    private static final int MAX_BYTES = 2_000_000;
    private static final int MAX_CHARS = 12_000;

    private final HttpClient http = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public String fetch(String url) {
        URI uri = checkedUri(url);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(10))
                .header("User-Agent", "CareerCopilot/1.0 (job posting reader)")
                .header("Accept", "text/html,text/plain")
                .GET().build();
        try {
            HttpResponse<InputStream> res = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = res.body()) {
                if (res.statusCode() >= 300) {
                    return "Could not read the posting: HTTP " + res.statusCode()
                            + (res.statusCode() < 400 ? " (redirects are not followed; use the final URL)" : "");
                }
                String html = new String(body.readNBytes(MAX_BYTES), StandardCharsets.UTF_8);
                return toText(html);
            }
        } catch (IOException e) {
            return "Could not read the posting: " + e.getMessage();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "Could not read the posting: interrupted";
        }
    }

    static URI checkedUri(String url) {
        URI uri;
        try {
            uri = URI.create(url.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Not a valid URL: " + url);
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!scheme.equals("http") && !scheme.equals("https") || uri.getHost() == null) {
            throw new IllegalArgumentException("Only http(s) URLs are allowed");
        }
        try {
            for (InetAddress address : InetAddress.getAllByName(uri.getHost())) {
                if (isInternal(address)) {
                    throw new IllegalArgumentException("That address is not public");
                }
            }
        } catch (UnknownHostException e) {
            throw new IllegalArgumentException("Unknown host " + uri.getHost());
        }
        return uri;
    }

    private static boolean isInternal(InetAddress a) {
        if (a.isLoopbackAddress() || a.isLinkLocalAddress() || a.isSiteLocalAddress()
                || a.isAnyLocalAddress() || a.isMulticastAddress()) {
            return true;
        }
        // IPv6 unique local addresses (fc00::/7) are private too.
        return a instanceof Inet6Address && (a.getAddress()[0] & 0xFE) == 0xFC;
    }

    static String toText(String html) {
        String text = html
                .replaceAll("(?is)<(script|style|noscript|svg)[^>]*>.*?</\\1>", " ")
                .replaceAll("(?i)<br\\s*/?>|</(p|div|li|h[1-6]|tr)>", "\n")
                .replaceAll("<[^>]+>", " ")
                .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replaceAll("[ \\t]+", " ")
                .replaceAll("\\s*\\n\\s*", "\n")
                .strip();
        return text.length() > MAX_CHARS ? text.substring(0, MAX_CHARS) + "\n[truncated]" : text;
    }
}
