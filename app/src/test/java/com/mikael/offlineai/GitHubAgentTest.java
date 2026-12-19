package com.mikael.offlineai;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GitHubAgentTest {
    @Test
    public void acceptsOwnerAndRepositoryNames() {
        assertTrue(GitHubAgent.isSafeRepository("mikael8367/Mikael-Offline-AI"));
        assertTrue(GitHubAgent.isSafeRepository("owner/repo.name"));
    }

    @Test
    public void rejectsMalformedRepositoryNames() {
        assertFalse(GitHubAgent.isSafeRepository(null));
        assertFalse(GitHubAgent.isSafeRepository("repo"));
        assertFalse(GitHubAgent.isSafeRepository("owner/repo/path"));
        assertFalse(GitHubAgent.isSafeRepository("../owner/repo"));
        assertFalse(GitHubAgent.isSafeRepository("owner/.."));
    }

    @Test
    public void acceptsSafeBranchNames() {
        assertTrue(GitHubAgent.isSafeBranchName("feature/github-tools"));
        assertTrue(GitHubAgent.isSafeBranchName("release-1.2"));
    }

    @Test
    public void rejectsUnsafeBranchNames() {
        assertFalse(GitHubAgent.isSafeBranchName(null));
        assertFalse(GitHubAgent.isSafeBranchName("../main"));
        assertFalse(GitHubAgent.isSafeBranchName("feature//bad"));
        assertFalse(GitHubAgent.isSafeBranchName("main.lock"));
        assertFalse(GitHubAgent.isSafeBranchName("feature bad"));
        assertFalse(GitHubAgent.isSafeBranchName("branch."));
    }

    @Test
    public void acceptsSafeRepositoryPaths() {
        assertTrue(GitHubAgent.isSafePath(""));
        assertTrue(GitHubAgent.isSafePath("README.md"));
        assertTrue(GitHubAgent.isSafePath("app/src/main/java/MainActivity.java"));
        assertTrue(GitHubAgent.isSafePath("folder name/file-name.txt"));
    }

    @Test
    public void rejectsPathTraversalAndAbsolutePaths() {
        assertFalse(GitHubAgent.isSafePath("../secret.txt"));
        assertFalse(GitHubAgent.isSafePath("app/../../secret.txt"));
        assertFalse(GitHubAgent.isSafePath("/etc/passwd"));
        assertFalse(GitHubAgent.isSafePath("app\\\\secret.txt"));
        assertFalse(GitHubAgent.isSafePath("./README.md"));
    }
}
