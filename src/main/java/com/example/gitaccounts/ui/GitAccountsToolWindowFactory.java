package com.example.gitaccounts.ui;

import com.example.gitaccounts.model.GitAccount;
import com.example.gitaccounts.service.GitAccountService;
import com.intellij.credentialStore.Credentials;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.ui.components.JBList;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.util.ui.JBUI;
import org.jetbrains.annotations.NotNull;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JOptionPane;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.awt.datatransfer.StringSelection;
import java.awt.Toolkit;

public final class GitAccountsToolWindowFactory implements ToolWindowFactory {
    @Override
    public void createToolWindowContent(@NotNull Project project, @NotNull ToolWindow toolWindow) {
        toolWindow.getContentManager().addContent(
                toolWindow.getContentManager().getFactory().createContent(new GitAccountsPanel(), "Accounts", false)
        );
    }

    private static final class GitAccountsPanel extends JPanel {
        private static final String DISABLE = "Disable";
        private static final String ENABLE = "Enable";
        private final GitAccountService service = GitAccountService.getInstance();
        private final JBList<GitAccount> accountList = new JBList<>();
        private final JButton toggle = new JButton(DISABLE);
        private final JButton defaultButton = new JButton("Set default");
        private final JButton copy = new JButton("Copy credentials");

        private GitAccountsPanel() {
            super(new BorderLayout(8, 8));
            setBorder(JBUI.Borders.empty(8));
            accountList.setEmptyText("No saved Git accounts");
            accountList.setCellRenderer((list, value, index, selected, focused) -> {
                String status = value.disabled() ? " [Disabled]" : "";
                JLabel label = new JLabel(value.name() + status + "  —  " + value.username() + "@" + value.host());
                label.setBorder(JBUI.Borders.empty(4));
                if (selected) {
                    label.setOpaque(true);
                    label.setBackground(list.getSelectionBackground());
                    label.setForeground(list.getSelectionForeground());
                }
                return label;
            });
            add(new JBScrollPane(accountList), BorderLayout.CENTER);

            JPanel buttons = new JPanel(new GridLayout(0, 3, 4, 4));
            JButton add = new JButton("Add");
            JButton edit = new JButton("Edit");
            JButton delete = new JButton("Delete");
            accountList.addListSelectionListener(event -> updateButtons());
            add.addActionListener(event -> showEditor(null));
            edit.addActionListener(event -> showEditor(accountList.getSelectedValue()));
            delete.addActionListener(event -> deleteSelected());
            defaultButton.addActionListener(event -> setDefault());
            toggle.addActionListener(event -> toggleSelected());
            copy.addActionListener(event -> copySelected());
            buttons.add(add);
            buttons.add(edit);
            buttons.add(delete);
            buttons.add(toggle);
            buttons.add(defaultButton);
            buttons.add(copy);
            add(buttons, BorderLayout.SOUTH);
            refresh();
        }

        private void refresh() {
            GitAccount selected = accountList.getSelectedValue();
            accountList.setModel(new JBList<>(service.getAccounts()).getModel());
            if (selected != null) {
                for (int index = 0; index < accountList.getModel().getSize(); index++) {
                    GitAccount account = accountList.getModel().getElementAt(index);
                    if (selected.id().equals(account.id())) {
                        accountList.setSelectedIndex(index);
                        break;
                    }
                }
            }
            updateButtons();
        }

        private void updateButtons() {
            GitAccount selected = accountList.getSelectedValue();
            boolean disabled = selected != null && selected.disabled();
            toggle.setEnabled(selected != null);
            toggle.setText(disabled ? ENABLE : DISABLE);
            defaultButton.setEnabled(selected != null && !disabled);
            copy.setEnabled(selected != null && !disabled);
        }

        private void toggleSelected() {
            GitAccount selected = accountList.getSelectedValue();
            if (selected != null) {
                service.setDisabled(selected.id(), !selected.disabled());
                refresh();
            }
        }

        private void showEditor(GitAccount existing) {
            JTextField name = new JTextField(existing == null ? "" : existing.name());
            JTextField host = new JTextField(existing == null ? "github.com" : existing.host());
            JTextField username = new JTextField(existing == null ? "" : existing.username());
            JPasswordField password = new JPasswordField();
            JPanel form = new JPanel(new GridLayout(0, 1, 4, 4));
            form.add(new JLabel("Account name"));
            form.add(name);
            form.add(new JLabel("Git host"));
            form.add(host);
            form.add(new JLabel("Username"));
            form.add(username);
            form.add(new JLabel("Password / Token"));
            form.add(password);
            int result = JOptionPane.showConfirmDialog(this, form, existing == null ? "Add Git account" : "Edit Git account", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (result == JOptionPane.OK_OPTION) {
                if (name.getText().isBlank() || host.getText().isBlank() || username.getText().isBlank() || password.getPassword().length == 0) {
                    Messages.showErrorDialog(this, "All fields are required.", "Invalid account");
                } else {
                    service.saveAccount(existing == null ? null : existing.id(), name.getText().trim(), host.getText().trim(), username.getText().trim(), new String(password.getPassword()), existing != null && existing.isDefault());
                    refresh();
                }
            }
        }

        private void deleteSelected() {
            GitAccount selected = accountList.getSelectedValue();
            if (selected != null && Messages.showYesNoDialog(this, "Delete '" + selected.name() + "'?", "Delete Git account", Messages.getQuestionIcon()) == Messages.YES) {
                service.deleteAccount(selected.id());
                refresh();
            }
        }

        private void setDefault() {
            GitAccount selected = accountList.getSelectedValue();
            if (selected != null) {
                service.setDefault(selected.id());
                refresh();
            }
        }

        private void copySelected() {
            GitAccount selected = accountList.getSelectedValue();
            if (selected != null) {
                Credentials credentials = service.getCredentials(selected.id());
                if (credentials != null) {
                    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(credentials.getUserName() + "\n" + credentials.getPassword()), null);
                    Messages.showInfoMessage(this, "Username and password/token copied to clipboard.", "Git account");
                }
            }
        }
    }
}
