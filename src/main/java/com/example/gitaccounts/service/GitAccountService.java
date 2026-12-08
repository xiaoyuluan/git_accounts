package com.example.gitaccounts.service;

import com.example.gitaccounts.model.GitAccount;
import com.intellij.credentialStore.CredentialAttributes;
import com.intellij.credentialStore.Credentials;
import com.intellij.ide.passwordSafe.PasswordSafe;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.application.ModalityState;
import com.intellij.openapi.components.PersistentStateComponent;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.components.State;
import com.intellij.openapi.components.Storage;
import com.intellij.util.messages.Topic;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.Locale;
import java.net.URI;

@Service(Service.Level.APP)
@State(name = "GitMultiAccount", storages = @Storage("git-multi-account.xml"))
public final class GitAccountService implements PersistentStateComponent<GitAccountService.State> {
    public interface Listener {
        void accountsChanged();
    }

    public static final Topic<Listener> ACCOUNTS_CHANGED =
            Topic.create("Git Multi Account changes", Listener.class, Topic.BroadcastDirection.NONE);
    private static final String PASSWORD_KEY_PREFIX = "git-multi-account:";
    private State state = new State();

    public static GitAccountService getInstance() {
        return ApplicationManager.getApplication().getService(GitAccountService.class);
    }

    public List<GitAccount> getAccounts() {
        return getAccounts(true);
    }

    public List<GitAccount> getEnabledAccounts() {
        return getAccounts(false);
    }

    private synchronized List<GitAccount> getAccounts(boolean includeDisabled) {
        List<GitAccount> result = new ArrayList<>();
        for (AccountState account : state.accounts) {
            if (includeDisabled || !account.disabled) {
                result.add(new GitAccount(account.id, account.name, account.host, account.username, account.disabled));
            }
        }
        return Collections.unmodifiableList(result);
    }

    public List<GitAccount> getAccountsForHost(String host) {
        List<GitAccount> result = new ArrayList<>();
        if (host != null) {
            String normalizedHost = normalizeHost(host);
            for (GitAccount account : getEnabledAccounts()) {
                if (normalizedHost.equals(normalizeHost(account.host()))) {
                    result.add(account);
                }
            }
        }
        return result;
    }

    private String normalizeHost(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }
        String candidate = value.trim();
        try {
            URI uri = URI.create(candidate.contains("://") ? candidate : "https://" + candidate);
            if (uri.getHost() != null) {
                return uri.getHost().toLowerCase(Locale.ROOT);
            }
        } catch (IllegalArgumentException ignored) {
            // Fall back to a plain host below.
        }
        int pathStart = candidate.indexOf('/');
        if (pathStart >= 0) {
            candidate = candidate.substring(0, pathStart);
        }
        int portStart = candidate.lastIndexOf(':');
        if (portStart > 0 && candidate.indexOf(':') == portStart) {
            candidate = candidate.substring(0, portStart);
        }
        return candidate.toLowerCase(Locale.ROOT);
    }

    public void saveAccount(String id, String name, String host, String username, String password) {
        AccountState target = find(id);
        boolean newAccount = target == null;
        if (newAccount) {
            target = new AccountState();
            target.id = UUID.randomUUID().toString();
        }
        PasswordSafe.getInstance().set(credentialsFor(target.id), new Credentials(username, password));
        if (newAccount) {
            state.accounts.add(target);
        }
        target.name = name;
        target.host = host;
        target.username = username;
        notifyAccountsChanged();
    }

    public void deleteAccount(String id) {
        PasswordSafe.getInstance().set(credentialsFor(id), null);
        if (state.accounts.removeIf(account -> account.id.equals(id))) {
            notifyAccountsChanged();
        }
    }

    public synchronized void moveAccount(String id, String anchorId, boolean afterAnchor) {
        AccountState moved = find(id);
        AccountState anchor = find(anchorId);
        if (moved != null && anchor != null && moved != anchor) {
            state.accounts.remove(moved);
            int anchorIndex = state.accounts.indexOf(anchor);
            state.accounts.add(afterAnchor ? anchorIndex + 1 : anchorIndex, moved);
            notifyAccountsChanged();
        }
    }

    public synchronized void setDisabled(String id, boolean disabled) {
        AccountState account = find(id);
        if (account != null && account.disabled != disabled) {
            account.disabled = disabled;
            notifyAccountsChanged();
        }
    }

    private void notifyAccountsChanged() {
        var application = ApplicationManager.getApplication();
        if (application.isDispatchThread()) {
            application.getMessageBus().syncPublisher(ACCOUNTS_CHANGED).accountsChanged();
        } else {
            application.invokeLater(this::notifyAccountsChanged, ModalityState.any(), application.getDisposed());
        }
    }

    private synchronized boolean isEnabled(String id) {
        AccountState account = find(id);
        return account != null && !account.disabled;
    }

    @Nullable
    public Credentials getCredentials(String id) {
        Credentials credentials = null;
        if (isEnabled(id)) {
            credentials = PasswordSafe.getInstance().get(credentialsFor(id));
        }
        return credentials;
    }

    private AccountState find(String id) {
        for (AccountState account : state.accounts) {
            if (account.id.equals(id)) {
                return account;
            }
        }
        return null;
    }

    private CredentialAttributes credentialsFor(String id) {
        return new CredentialAttributes(PASSWORD_KEY_PREFIX + id);
    }

    @Override
    public @Nullable State getState() {
        return state;
    }

    @Override
    public synchronized void loadState(State state) {
        this.state = state == null ? new State() : state;
        if (this.state.accounts == null) {
            this.state.accounts = new ArrayList<>();
        } else {
            // Preserve the old preferred account when upgrading to list-based priority.
            this.state.accounts.sort(Comparator.comparing((AccountState account) -> !account.isDefault));
            for (AccountState account : this.state.accounts) {
                account.isDefault = false;
            }
        }
        notifyAccountsChanged();
    }

    public static class State {
        public List<AccountState> accounts = new ArrayList<>();
    }

    public static class AccountState {
        public String id;
        public String name = "";
        public String host = "";
        public String username = "";
        public boolean isDefault;
        public boolean disabled;
    }
}
