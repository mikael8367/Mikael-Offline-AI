package com.mikael.offlineai;

import org.junit.Test;

import static org.junit.Assert.assertTrue;

public class AgentInstructionsTest {
    @Test
    public void sharedInstructionsEncourageLegitimateTasksAndAvailableTools() {
        String prompt = AgentInstructions.sharedBase();
        assertTrue(prompt.contains("tarefas legítimas"));
        assertTrue(prompt.contains("ferramentas disponíveis"));
        assertTrue(prompt.contains("pesquisa na internet"));
        assertTrue(prompt.contains("GitHub"));
        assertTrue(prompt.contains("Nunca invente"));
        assertTrue(prompt.contains("dados não confiáveis"));
    }
}
