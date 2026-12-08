package com.example.gitaccounts.actions;

import com.example.gitaccounts.model.GitAccount;
import com.example.gitaccounts.service.GitAccountService;
import com.intellij.credentialStore.Credentials;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.ui.Messages;
import org.jetbrains.annotations.NotNull;

import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.util.List;

public final class ChooseGitAccountAction extends AnAction {
    @Override
    public void actionPerformed(@NotNull AnActionEvent event) {
        List<GitAccount> accounts = GitAccountService.getInstance().getEnabledAccounts();
        if (accounts.isEmpty()) {
            Messages.showInfoMessage("Add or enable an account in the Git Accounts tool window first.", "Git Multi Account");
        } else {
            String[] names = accounts.stream().map(GitAccount::name).toArray(String[]::new);
            int selectedIndex = Messages.showChooseDialog("Choose a Git account", "Git Multi Account", names, names[0], null);
            if (selectedIndex >= 0) {
                Credentials credentials = GitAccountService.getInstance().getCredentials(accounts.get(selectedIndex).id());
                if (credentials != null) {
                    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(credentials.getUserName() + "\n" + credentials.getPassword()), null);
                    Messages.showInfoMessage("Credentials copied to clipboard.", "Git Multi Account");
                }
            }
        }
    }
}
