package com.talha.invoicesnap.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class KnowledgeBaseTest {

    private static final String KB =
            "# Scan an invoice\nkeywords: scan camera photo receipt\nTap the camera button.\n"
                    + "# Budgets\nkeywords: budget limit bajet\nSet a monthly limit.\n";

    @Test
    public void findsBudgetChunkForRomanUrduQuestion() {
        List<KnowledgeBase.Hit> hits = new KnowledgeBase(KB).search("budget kaise set karun", 2, 0.1);
        assertEquals("Budgets", hits.get(0).chunk.title);
    }

    @Test
    public void unrelatedQuestionBelowThreshold() {
        assertTrue(new KnowledgeBase(KB).search("weather tomorrow", 2, 2.5).isEmpty());
    }
}
