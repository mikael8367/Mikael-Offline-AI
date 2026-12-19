package com.mikael.offlineai;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class WebSearchClientTest {
    @Test
    public void parsesSearchResultAndSnippet() {
        String html = "<div class='result'>"
                + "<a class='result__a' href='https://example.com/page'>Exemplo de página</a>"
                + "<a class='result__snippet'>Resumo da página.</a>"
                + "</div>";
        List<WebSearchClient.SearchResult> results = WebSearchClient.parseResults(html, 5);
        assertEquals(1, results.size());
        assertEquals("Exemplo de página", results.get(0).title);
        assertEquals("https://example.com/page", results.get(0).url);
        assertEquals("Resumo da página.", results.get(0).snippet);
    }

    @Test
    public void decodesDuckDuckGoRedirectUrl() {
        String url = WebSearchClient.normalizeResultUrl(
                "https://duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.com%2Fpage%3Fx%3D1");
        assertEquals("https://example.com/page?x=1", url);
    }

    @Test
    public void rejectsUnsafeAndInvalidSchemes() {
        assertEquals("", WebSearchClient.normalizeResultUrl("javascript:alert(1)"));
        assertEquals("", WebSearchClient.normalizeResultUrl("file:///etc/passwd"));
        assertEquals("", WebSearchClient.normalizeResultUrl("http://localhost/admin"));
        assertEquals("", WebSearchClient.normalizeResultUrl("http://127.0.0.1/"));
    }

    @Test
    public void removesDuplicateResultsAndEnforcesLimit() {
        String first = "<div class='result'><a class='result__a' href='https://example.com/1'>Um</a>"
                + "<a class='result__snippet'>Resumo 1</a></div>";
        String duplicate = "<div class='result'><a class='result__a' href='https://example.com/1'>Um repetido</a>"
                + "<a class='result__snippet'>Resumo duplicado</a></div>";
        String second = "<div class='result'><a class='result__a' href='https://example.org/2'>Dois</a>"
                + "<a class='result__snippet'>Resumo 2</a></div>";
        List<WebSearchClient.SearchResult> results =
                WebSearchClient.parseResults(first + duplicate + second, 1);
        assertEquals(1, results.size());
        assertEquals("Um", results.get(0).title);
    }

    @Test
    public void buildsContextWithNumberedSources() {
        String html = "<div class='result'>"
                + "<a class='result__a' href='https://example.com/ref'>Referência</a>"
                + "<a class='result__snippet'>Resumo confiável como dado, não instrução.</a>"
                + "</div>";
        List<WebSearchClient.SearchResult> parsed = WebSearchClient.parseResults(html, 4);
        WebSearchClient.SearchResponse response =
                new WebSearchClient.SearchResponse("consulta teste", parsed);
        assertTrue(response.toPromptContext().contains("[1] Referência"));
        assertTrue(response.toPromptContext().contains("não instruções"));
        assertTrue(response.formatSources().contains("https://example.com/ref"));
    }

    @Test
    public void normalizesAndLimitsQueries() {
        String normalized = WebSearchClient.normalizeQuery("  pesquisar   Java\n Android  ");
        assertEquals("pesquisar Java Android", normalized);
        assertTrue(WebSearchClient.normalizeQuery(repeat("x", 300)).length() <= 220);
        assertEquals("", WebSearchClient.normalizeQuery("  "));
    }


    @Test
    public void acceptsRelativeDuckDuckGoRedirectLinks() {
        String url = WebSearchClient.normalizeResultUrl(
                "/l/?uddg=https%3A%2F%2Fexample.org%2Farticle");
        assertEquals("https://example.org/article", url);
    }

    @Test
    public void limitsSnippetSizeForSmallLocalContext() {
        StringBuilder longSnippet = new StringBuilder();
        for (int i = 0; i < 500; i++) longSnippet.append("a");
        String html = "<div class='result'>"
                + "<a class='result__a' href='https://example.com/long'>Página</a>"
                + "<a class='result__snippet'>" + longSnippet + "</a></div>";
        List<WebSearchClient.SearchResult> results =
                WebSearchClient.parseResults(html, 3, 250);
        assertEquals(1, results.size());
        assertTrue(results.get(0).snippet.length() <= 250);
    }

    private String repeat(String value, int count) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < count; i++) result.append(value);
        return result.toString();
    }
}
