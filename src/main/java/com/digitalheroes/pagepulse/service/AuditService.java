package com.digitalheroes.pagepulse.service;

import com.digitalheroes.pagepulse.dto.AuditReport;
import com.digitalheroes.pagepulse.exception.InvalidUrlException;
import com.digitalheroes.pagepulse.exception.PageFetchException;
import com.digitalheroes.pagepulse.exception.UnsupportedContentTypeException;
import org.jsoup.Connection;
import org.jsoup.HttpStatusException;
import org.jsoup.Jsoup;
import org.jsoup.UnsupportedMimeTypeException;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Service;

import java.net.MalformedURLException;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.UnknownHostException;
import java.util.regex.Pattern;

@Service
public class AuditService {

    // Design decision: a hard timeout on the outbound fetch.
    // Without one, a single slow/hanging target site would tie up a
    // request thread indefinitely. 8s is generous enough for slow sites
    // but still fails fast for a "give me the report" tool.
    private static final int TIMEOUT_MS = 8_000;

    // Some sites reject requests with no browser-like User-Agent.
    private static final String USER_AGENT =
            "Mozilla/5.0 (compatible; PagePulseBot/1.0; +https://digitalheroesco.com)";

    private static final Pattern WORD_PATTERN = Pattern.compile("\\S+");

    public AuditReport audit(String rawUrl) {
        URL validatedUrl = validateAndNormalize(rawUrl);

        long start = System.currentTimeMillis();
        Connection.Response response;
        try {
            response = Jsoup.connect(validatedUrl.toString())
                    .userAgent(USER_AGENT)
                    .timeout(TIMEOUT_MS)
                    .followRedirects(true)
                    .ignoreHttpErrors(true) // we want to report 4xx/5xx, not throw on them
                    .execute();
        } catch (UnsupportedMimeTypeException e) {
            // Jsoup already identified this as non-HTML (e.g. a PDF or image)
            throw new UnsupportedContentTypeException(
                    "URL did not return an HTML page (content type: " + e.getMimeType() + ")");
        } catch (SocketTimeoutException e) {
            throw new PageFetchException("Request timed out after " + TIMEOUT_MS + "ms while fetching " + validatedUrl);
        } catch (UnknownHostException e) {
            throw new PageFetchException("Could not resolve host for " + validatedUrl);
        } catch (HttpStatusException e) {
            // Only reachable if ignoreHttpErrors were false; kept as a safety net.
            throw new PageFetchException("Server responded with HTTP " + e.getStatusCode() + " for " + validatedUrl);
        } catch (java.io.IOException e) {
            throw new PageFetchException("Failed to fetch " + validatedUrl + ": " + e.getMessage(), e);
        }

        long responseTimeMs = System.currentTimeMillis() - start;

        String contentType = response.contentType() == null ? "" : response.contentType();
        if (!contentType.toLowerCase().contains("html")) {
            throw new UnsupportedContentTypeException(
                    "URL did not return an HTML page (content type: " + contentType + ")");
        }

        Document doc;
        try {
            doc = response.parse();
        } catch (java.io.IOException e) {
            throw new PageFetchException("Failed to parse response body from " + validatedUrl, e);
        }

        return buildReport(validatedUrl.toString(), response.statusCode(), responseTimeMs, doc);
    }

    private AuditReport buildReport(String url, int statusCode, long responseTimeMs, Document doc) {
        String title = doc.title() == null || doc.title().isBlank() ? "(no title found)" : doc.title().trim();

        Element metaDescTag = doc.selectFirst("meta[name=description]");
        String metaDescription = (metaDescTag != null && metaDescTag.hasAttr("content"))
                ? metaDescTag.attr("content").trim()
                : "(no meta description found)";
        if (metaDescription.isBlank()) {
            metaDescription = "(no meta description found)";
        }

        int h1Count = doc.select("h1").size();

        var images = doc.select("img");
        int totalImages = images.size();
        int missingAlt = 0;
        for (Element img : images) {
            // Missing OR empty alt both count as "missing" for accessibility purposes -
            // an empty alt="" is only acceptable for genuinely decorative images, and we
            // can't tell that automatically, so we flag it and let a human confirm.
            if (!img.hasAttr("alt") || img.attr("alt").isBlank()) {
                missingAlt++;
            }
        }

        String bodyText = doc.body() != null ? doc.body().text() : "";
        long wordCount = bodyText.isBlank() ? 0 : WORD_PATTERN.matcher(bodyText).results().count();

        return new AuditReport(
                url,
                statusCode,
                responseTimeMs,
                title,
                metaDescription,
                h1Count,
                missingAlt,
                totalImages,
                wordCount
        );
    }

    /**
     * Design decision: validate the URL ourselves before handing it to Jsoup.
     * Jsoup's own errors for a malformed string are generic IllegalArgumentExceptions
     * that don't distinguish "not a URL at all" from "unreachable host", which makes
     * it hard to return a useful message to the client. We normalize here (defaulting
     * to https:// if no scheme was given, since that's what a human typing a bare
     * domain almost always means) and fail fast with a clear message otherwise.
     */
    private URL validateAndNormalize(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new InvalidUrlException("url must not be blank");
        }

        String candidate = rawUrl.trim();
        if (!candidate.matches("^https?://.*")) {
            candidate = "https://" + candidate;
        }

        try {
            URL url = new URL(candidate);
            if (url.getHost() == null || url.getHost().isBlank()) {
                throw new InvalidUrlException("URL has no host: " + rawUrl);
            }
            return url;
        } catch (MalformedURLException e) {
            throw new InvalidUrlException("Not a valid URL: " + rawUrl);
        }
    }
}
