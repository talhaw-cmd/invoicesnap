package com.talha.invoicesnap.assistant;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * The app-help knowledge base (retrieval half of the RAG). It parses {@code assets/help_kb.txt}:
 * <pre>
 * # Title
 * keywords: space separated words, English and Roman Urdu
 * Body text...
 * </pre>
 * Chunks are ranked with a small TF-IDF style score: title x3, keywords x2, body x1, each
 * weighted by inverse document frequency so rare words count more than common ones.
 */
public class KnowledgeBase {

    public static class Chunk {
        public final String title;
        public final String body;
        final LinkedHashSet<String> titleTokens;
        final LinkedHashSet<String> keywordTokens;
        final LinkedHashSet<String> bodyTokens;

        Chunk(String title, String keywords, String body) {
            this.title = title;
            this.body = body;
            this.titleTokens = Tokenizer.tokens(title);
            this.keywordTokens = Tokenizer.tokens(keywords);
            this.bodyTokens = Tokenizer.tokens(body);
        }
    }

    public static class Hit {
        public final Chunk chunk;
        public final double score;

        Hit(Chunk chunk, double score) {
            this.chunk = chunk;
            this.score = score;
        }
    }

    private final List<Chunk> chunks = new ArrayList<>();
    private final Map<String, Integer> docFreq = new HashMap<>();

    public KnowledgeBase(String text) {
        parse(text == null ? "" : text);
        for (Chunk c : chunks) {
            LinkedHashSet<String> all = new LinkedHashSet<>();
            all.addAll(c.titleTokens);
            all.addAll(c.keywordTokens);
            all.addAll(c.bodyTokens);
            for (String t : all) {
                Integer n = docFreq.get(t);
                docFreq.put(t, n == null ? 1 : n + 1);
            }
        }
    }

    public int size() {
        return chunks.size();
    }

    private void parse(String text) {
        String title = null;
        String keywords = "";
        StringBuilder body = new StringBuilder();
        for (String line : text.split("\\r?\\n")) {
            if (line.startsWith("# ")) {
                add(title, keywords, body.toString());
                title = line.substring(2).trim();
                keywords = "";
                body.setLength(0);
            } else if (title != null && line.toLowerCase().startsWith("keywords:")) {
                keywords = line.substring("keywords:".length());
            } else if (title != null) {
                body.append(line).append('\n');
            }
        }
        add(title, keywords, body.toString());
    }

    private void add(String title, String keywords, String body) {
        if (title != null && !title.isEmpty() && !body.trim().isEmpty()) {
            chunks.add(new Chunk(title, keywords, body.trim()));
        }
    }

    private double idf(String token) {
        Integer n = docFreq.get(token);
        int df = n == null ? 0 : n;
        return Math.log(1.0 + (double) (chunks.size() + 1) / (df + 1));
    }

    /** Best chunks for the query with score >= minScore, highest first, at most k. */
    public List<Hit> search(String query, int k, double minScore) {
        LinkedHashSet<String> q = Tokenizer.tokens(query);
        List<Hit> hits = new ArrayList<>();
        if (q.isEmpty()) {
            return hits;
        }
        for (Chunk c : chunks) {
            double score = 0;
            for (String t : q) {
                double w = idf(t);
                if (c.titleTokens.contains(t)) {
                    score += 3 * w;
                }
                if (c.keywordTokens.contains(t)) {
                    score += 2 * w;
                }
                if (c.bodyTokens.contains(t)) {
                    score += w;
                }
            }
            if (score >= minScore) {
                hits.add(new Hit(c, score));
            }
        }
        Collections.sort(hits, (a, b) -> Double.compare(b.score, a.score));
        return hits.size() > k ? new ArrayList<>(hits.subList(0, k)) : hits;
    }
}
