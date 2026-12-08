package com.example.gitaccounts.auth;

import com.example.gitaccounts.model.GitAccount;
import com.example.gitaccounts.service.GitAccountService;
import com.intellij.credentialStore.Credentials;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ModalityState;
import com.intellij.util.AuthData;
import git4idea.remote.GitHttpAuthDataProvider;
import org.jetbrains.annotations.Nullable;

import java.net.URI;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public final class GitMultiAccountAuthProvider implements GitHttpAuthDataProvider {
    @Override
    public @Nullable AuthData getAuthData(Project project, String url, String login) {
        String host = getHost(url);
        GitAccountService service = GitAccountService.getInstance();
        List<GitAccount> accounts = service.getAccountsForHost(host);
        if (login != null && !login.isEmpty()) {
            accounts.removeIf(account -> !login.equals(account.username()));
        }
        if (accounts.isEmpty()) {
            return null;
        }

        GitAccount selected = chooseAccount(accounts);
        if (selected == null) {
            return null;
        }
        Credentials credentials = service.getCredentials(selected.id());
        String password = credentials == null ? null : credentials.getPasswordAsString();
        if (password == null || password.isEmpty() || !selected.username().equals(credentials.getUserName())) {
            return null;
        }
        return new AuthData(selected.username(), password);
    }

    @Override
    public @Nullable AuthData getAuthData(Project project, String url) {
        return getAuthData(project, url, null);
    }

    @Override
    public void forgetPassword(Project project, String url, AuthData authData) {
        // Keep saved accounts. A failed request should not silently delete credentials.
    }

    @Nullable
    private GitAccount chooseAccount(List<GitAccount> accounts) {
        if (accounts.size() == 1) {
            return accounts.get(0);
        }
        accounts.sort(Comparator.comparing(GitAccount::isDefault).reversed());
        String[] names = accounts.stream().map(GitAccount::name).toArray(String[]::new);
        AtomicInteger selectedIndex = new AtomicInteger(-1);
        Runnable chooser = () -> selectedIndex.set(Messages.showChooseDialog(
                "Choose the Git account for this remote",
                "Git Multi Account",
                names,
                names[0],
                null
        ));
        if (ApplicationManager.getApplication().isDispatchThread()) {
            chooser.run();
        } else {
            ApplicationManager.getApplication().invokeAndWait(chooser, ModalityState.any());
        }
        if (selectedIndex.get() >= 0) {
            return accounts.get(selectedIndex.get());
        }
        return null;
    }

    @Nullable
    private String getHost(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String candidate = url.trim();
        try {
            if (!candidate.contains("://")) {
                candidate = "https://" + candidate;
            }
            URI remote = URI.create(candidate);
            return remote.getHost();
        } catch (IllegalArgumentException ignored) {
            return getPlainHost(url);
        }
    }

    @Nullable
    private String getPlainHost(String url) {
        String candidate = url.trim();
        int schemeEnd = candidate.indexOf("://");
        if (schemeEnd >= 0) {
            candidate = candidate.substring(schemeEnd + 3);
        }
        int pathStart = candidate.indexOf('/');
        if (pathStart >= 0) {
            candidate = candidate.substring(0, pathStart);
        }
        int portStart = candidate.lastIndexOf(':');
        if (portStart > 0) {
            candidate = candidate.substring(0, portStart);
        }
        return candidate.isBlank() ? null : candidate;
    }
}
