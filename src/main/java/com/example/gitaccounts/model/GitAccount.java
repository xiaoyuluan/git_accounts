package com.example.gitaccounts.model;

import java.util.Objects;

public final class GitAccount {
    private final String id;
    private final String name;
    private final String host;
    private final String username;
    private final boolean isDefault;
    private final boolean disabled;

    public GitAccount(String id, String name, String host, String username, boolean isDefault, boolean disabled) {
        this.id = id;
        this.name = name;
        this.host = host;
        this.username = username;
        this.isDefault = isDefault;
        this.disabled = disabled;
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public String host() {
        return host;
    }

    public String username() {
        return username;
    }

    public boolean isDefault() {
        return isDefault;
    }

    public boolean disabled() {
        return disabled;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof GitAccount)) {
            return false;
        }
        GitAccount account = (GitAccount) other;
        return isDefault == account.isDefault && disabled == account.disabled
                && Objects.equals(id, account.id) && Objects.equals(name, account.name)
                && Objects.equals(host, account.host) && Objects.equals(username, account.username);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, host, username, isDefault, disabled);
    }

    @Override
    public String toString() {
        return "GitAccount[id=" + id + ", name=" + name + ", host=" + host + ", username=" + username
                + ", isDefault=" + isDefault + ", disabled=" + disabled + "]";
    }
}
