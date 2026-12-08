package com.example.gitaccounts.ui;

import com.example.gitaccounts.model.GitAccount;
import com.example.gitaccounts.service.GitAccountService;
import com.intellij.credentialStore.Credentials;
import com.intellij.icons.AllIcons;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.ActionToolbar;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.DefaultActionGroup;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.project.DumbAwareAction;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.wm.ToolWindow;
import com.intellij.openapi.wm.ToolWindowFactory;
import com.intellij.ui.RowsDnDSupport;
import com.intellij.ui.components.JBList;
import com.intellij.ui.components.JBScrollPane;
import com.intellij.ui.content.Content;
import com.intellij.ui.content.ContentManager;
import com.intellij.util.ui.EditableModel;
import com.intellij.util.ui.JBUI;
import com.intellij.util.ui.UIUtil;
import org.jetbrains.annotations.NotNull;

import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JOptionPane;
import javax.swing.JTextField;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.datatransfer.StringSelection;
import java.awt.Toolkit;
import java.util.function.Predicate;

public final class GitAccountsToolWindowFactory implements ToolWindowFactory {
    @Override
    public void createToolWindowContent(@NotNull Project project, @NotNull ToolWindow toolWindow) {
        GitAccountsPanel panel = new GitAccountsPanel();
        ContentManager manager = toolWindow.getContentManager();
        Content content = manager.getFactory().createContent(panel, "", false);
        ApplicationManager.getApplication().getMessageBus().connect(content)
                .subscribe(GitAccountService.ACCOUNTS_CHANGED, panel::refresh);
        panel.refresh();
        manager.addContent(content);
    }

    private static final class GitAccountsPanel extends JPanel implements EditableModel {
        private final GitAccountService service = GitAccountService.getInstance();
        private final JBList<GitAccount> accountList = new JBList<GitAccount>() {
            @Override
            public boolean getScrollableTracksViewportWidth() {
                return true;
            }
        };
        private final ActionToolbar toolbar;

        private GitAccountsPanel() {
            super(new BorderLayout());
            accountList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            accountList.setEmptyText("No saved Git accounts");
            accountList.setCellRenderer(new AccountRow());
            accountList.setToolTipText("Drag accounts up or down to change their priority");
            RowsDnDSupport.install(accountList, this);
            toolbar = createToolbar();
            toolbar.setTargetComponent(accountList);
            add(toolbar.getComponent(), BorderLayout.NORTH);
            add(new JBScrollPane(accountList), BorderLayout.CENTER);
            accountList.addListSelectionListener(event -> {
                if (!event.getValueIsAdjusting()) {
                    toolbar.updateActionsImmediately();
                }
            });
        }

        private ActionToolbar createToolbar() {
            DefaultActionGroup group = new DefaultActionGroup();
            group.add(action("Add account", AllIcons.General.Add, account -> true, this::addRow));
            group.add(action("Edit account", AllIcons.Actions.Edit, account -> account != null,
                    () -> showEditor(accountList.getSelectedValue())));
            group.add(action("Delete account", AllIcons.General.Remove, account -> account != null,
                    () -> removeRow(accountList.getSelectedIndex())));
            group.addSeparator();
            group.add(new DumbAwareAction("Disable account", null, AllIcons.Actions.Suspend) {
                @Override
                public void update(@NotNull AnActionEvent event) {
                    GitAccount account = accountList.getSelectedValue();
                    boolean disabled = account != null && account.disabled();
                    event.getPresentation().setEnabled(account != null);
                    event.getPresentation().setText(disabled ? "Enable account" : "Disable account");
                    event.getPresentation().setIcon(disabled ? AllIcons.Actions.Resume : AllIcons.Actions.Suspend);
                }

                @Override
                public void actionPerformed(@NotNull AnActionEvent event) {
                    toggleSelected();
                }
            });
            group.add(action("Copy credentials", AllIcons.Actions.Copy,
                    account -> account != null && !account.disabled(), this::copySelected));
            return ActionManager.getInstance().createActionToolbar("GitAccounts.Toolbar", group, true);
        }

        private DumbAwareAction action(String text, Icon icon, Predicate<GitAccount> enabled, Runnable perform) {
            return new DumbAwareAction(text, null, icon) {
                @Override
                public void update(@NotNull AnActionEvent event) {
                    event.getPresentation().setEnabled(enabled.test(accountList.getSelectedValue()));
                }

                @Override
                public void actionPerformed(@NotNull AnActionEvent event) {
                    perform.run();
                }
            };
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
            toolbar.updateActionsImmediately();
        }

        private void toggleSelected() {
            GitAccount selected = accountList.getSelectedValue();
            if (selected != null) {
                service.setDisabled(selected.id(), !selected.disabled());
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
                    service.saveAccount(existing == null ? null : existing.id(), name.getText().trim(), host.getText().trim(), username.getText().trim(), new String(password.getPassword()));
                }
            }
        }

        @Override
        public void addRow() {
            showEditor(null);
        }

        @Override
        public void removeRow(int index) {
            if (index < 0 || index >= accountList.getModel().getSize()) {
                return;
            }
            GitAccount selected = accountList.getModel().getElementAt(index);
            if (selected != null && Messages.showYesNoDialog(this, "Delete '" + selected.name() + "'?", "Delete Git account", Messages.getQuestionIcon()) == Messages.YES) {
                service.deleteAccount(selected.id());
            }
        }

        @Override
        public boolean canExchangeRows(int from, int to) {
            int size = accountList.getModel().getSize();
            return from >= 0 && from < size && to >= 0 && to < size && from != to;
        }

        @Override
        public void exchangeRows(int from, int to) {
            if (canExchangeRows(from, to)) {
                GitAccount moved = accountList.getModel().getElementAt(from);
                GitAccount anchor = accountList.getModel().getElementAt(to);
                service.moveAccount(moved.id(), anchor.id(), from < to);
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

    private static final class AccountRow extends JPanel implements ListCellRenderer<GitAccount> {
        private final JLabel name = new JLabel();
        private final JLabel details = new JLabel();
        private final JLabel status = new JLabel();

        private AccountRow() {
            super(new BorderLayout(JBUI.scale(8), 0));
            setBorder(JBUI.Borders.empty(6, 10));
            JPanel identity = new JPanel(new GridLayout(2, 1, 0, JBUI.scale(2)));
            identity.setOpaque(false);
            name.putClientProperty("html.disable", true);
            details.putClientProperty("html.disable", true);
            identity.add(name);
            identity.add(details);
            add(identity, BorderLayout.CENTER);
            add(status, BorderLayout.EAST);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends GitAccount> list, GitAccount account,
                                                       int index, boolean selected, boolean focused) {
            Color foreground = selected ? list.getSelectionForeground() : list.getForeground();
            Color secondary = selected ? foreground : UIUtil.getContextHelpForeground();
            setBackground(selected ? list.getSelectionBackground() : list.getBackground());
            name.setText(account.name());
            name.setFont(list.getFont().deriveFont(Font.BOLD));
            name.setForeground(account.disabled() ? secondary : foreground);
            details.setText(account.username() + "   ·   " + account.host());
            details.setFont(JBUI.Fonts.smallFont());
            details.setForeground(secondary);
            String state = account.disabled() ? "Disabled" : "";
            status.setText(state);
            status.setVisible(!state.isEmpty());
            status.setFont(JBUI.Fonts.smallFont());
            status.setForeground(account.disabled() ? secondary : foreground);
            getAccessibleContext().setAccessibleName(account.name() + ", " + details.getText() + " " + state);
            return this;
        }
    }
}
