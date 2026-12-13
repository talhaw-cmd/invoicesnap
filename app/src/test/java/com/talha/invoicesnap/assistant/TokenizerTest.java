package com.talha.invoicesnap.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TokenizerTest {

    @Test
    public void dropsStopwordsAndShortWords() {
        assertTrue(Tokenizer.tokens("mera is mahine ka kharcha kitna hai").isEmpty());
    }

    @Test
    public void stemsPlurals() {
        assertTrue(Tokenizer.tokens("invoices categories").contains("invoice"));
        assertTrue(Tokenizer.tokens("invoices categories").contains("category"));
    }

    @Test
    public void dedupes() {
        assertEquals(1, Tokenizer.tokens("milk milk Milk").size());
    }
}
