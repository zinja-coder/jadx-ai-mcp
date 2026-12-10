package com.zin.jadxaimcp.ui;

import com.zin.jadxaimcp.JadxAIMCP;
import jadx.gui.ui.MainWindow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import java.awt.*;
import java.util.function.Supplier;

public class PluginMenu {
    private static final Logger logger = LoggerFactory.getLogger(PluginMenu.class);
    private final MainWindow mainWindow;
    private final Supplier<JMenu> nativePluginsMenuSupplier;
    private final Supplier<JMenuBar> menuBarSupplier;
    private final JadxAIMCP plugin;
    private JMenu mcpMenu;
    private JMenu parentPluginsMenu;
    private boolean createdFallbackPluginsMenu;

    public PluginMenu(MainWindow mainWindow, JadxAIMCP plugin) {
        this(mainWindow,
                () -> mainWindow != null ? mainWindow.getPluginsMenu() : null,
                () -> mainWindow != null ? mainWindow.getJMenuBar() : null,
                plugin);
    }

    PluginMenu(MainWindow mainWindow,
               Supplier<JMenu> nativePluginsMenuSupplier,
               Supplier<JMenuBar> menuBarSupplier,
               JadxAIMCP plugin) {
        this.mainWindow = mainWindow;
        this.nativePluginsMenuSupplier = nativePluginsMenuSupplier;
        this.menuBarSupplier = menuBarSupplier;
        this.plugin = plugin;
    }

    /**
     * @return void
     * 
     *         This method creates and adds plugin UI menu items to the JADX menu
     *         bar.
     *         1. It runs on the Swing EDT thread using SwingUtilities.invokeLater()
     *         2. It retrieves JADX's native Plugins menu via
     *         {@link MainWindow#getPluginsMenu()} (falling back to menu bar
     *         lookup/creation if unavailable)
     *         3. It creates a "JADX AI MCP Server" submenu with the following
     *         items:
     *         - Configure Port: Opens dialog to change server port
     *         - Allow Remote Access (Unauthenticated): Toggles remote bind
     *         - Default Port: Resets to default port (8650) and restarts server
     *         - Restart Server: Manually restarts the MCP server
     *         - Server Status: Shows current server status and connection details
     *         4. It adds the submenu to the plugins menu and retains a reference
     *         to the parent menu for clean removal
     * 
     *         All UI operations are performed on the EDT to ensure thread safety.
     */
    public void addMenuItems() {
        SwingUtilities.invokeLater(() -> {
            try {
                if (mcpMenu != null) {
                    removeMenuItemsOnEdt();
                }

                JMenuBar menuBar = menuBarSupplier.get();
                JMenu nativePluginsMenu = nativePluginsMenuSupplier.get();
                if (nativePluginsMenu == null && menuBar == null) {
                    logger.warn("JADX-AI-MCP Plugin: Menu bar not found");
                    return;
                }

                JMenu newMcpMenu = new JMenu("JADX AI MCP Server");

                // 1. Configure Port
                JMenuItem portItem = new JMenuItem("Configure Port...");
                portItem.addActionListener(e -> showPortConfigDialog());

                JCheckBoxMenuItem remoteAccessItem = new JCheckBoxMenuItem(
                        "Allow Remote Access (Unauthenticated)", plugin.isRemoteAccessEnabled());
                remoteAccessItem.addActionListener(e -> {
                    boolean enabled = remoteAccessItem.isSelected();
                    if (enabled && !confirmRemoteAccess()) {
                        remoteAccessItem.setSelected(false);
                        return;
                    }
                    plugin.setRemoteAccessEnabled(enabled);
                    plugin.restartServer();
                });

                // 2. Default Port
                JMenuItem defaultPortItem = new JMenuItem("Default Port");
                defaultPortItem.addActionListener(e -> {
                    plugin.resetToDefaultPort();
                    plugin.restartServer();
                });

                // 3. Restart Server
                JMenuItem restartItem = new JMenuItem("Restart Server");
                restartItem.addActionListener(e -> plugin.restartServer());

                // 4. Server Status
                JMenuItem statusItem = new JMenuItem("Server Status");
                statusItem.addActionListener(e -> showServerStatus());

                newMcpMenu.add(portItem);
                newMcpMenu.add(remoteAccessItem);
                newMcpMenu.add(defaultPortItem);
                newMcpMenu.addSeparator();
                newMcpMenu.add(restartItem);
                newMcpMenu.add(statusItem);

                JMenu pluginsMenu = resolvePluginsMenu(nativePluginsMenu, menuBar);
                pluginsMenu.add(newMcpMenu);
                mcpMenu = newMcpMenu;
                parentPluginsMenu = pluginsMenu;
                pluginsMenu.revalidate();
                pluginsMenu.repaint();
                if (menuBar != null) {
                    menuBar.revalidate();
                    menuBar.repaint();
                }

                logger.debug("JADX-AI-MCP Plugin: Menu items added");
            } catch (Exception e) {
                logger.error("JADX-AI-MCP Plugin Error: Failed to add menu items", e);
            }
        });
    }

    public void removeMenuItems() {
        SwingUtilities.invokeLater(this::removeMenuItemsOnEdt);
    }

    private void removeMenuItemsOnEdt() {
        if (mcpMenu == null) {
            return;
        }
        try {
            JMenuBar menuBar = menuBarSupplier.get();
            if (parentPluginsMenu != null) {
                parentPluginsMenu.remove(mcpMenu);
                parentPluginsMenu.revalidate();
                parentPluginsMenu.repaint();

                if (createdFallbackPluginsMenu && menuBar != null
                        && parentPluginsMenu.getMenuComponentCount() == 0) {
                    menuBar.remove(parentPluginsMenu);
                    menuBar.revalidate();
                }
            }
            if (menuBar != null) {
                menuBar.repaint();
            }
            mcpMenu = null;
            parentPluginsMenu = null;
            createdFallbackPluginsMenu = false;
            logger.debug("JADX-AI-MCP Plugin: Menu items removed");
        } catch (Exception e) {
            logger.error("JADX-AI-MCP Plugin Error: Failed to remove menu items", e);
        }
    }

    private JMenu resolvePluginsMenu(JMenu nativePluginsMenu, JMenuBar menuBar) {
        if (nativePluginsMenu != null) {
            createdFallbackPluginsMenu = false;
            return nativePluginsMenu;
        }
        return findOrCreatePluginsMenu(menuBar);
    }

    /**
     * @param menuBar The main window's menu bar
     * @return JMenu The existing or newly created Plugins menu
     * 
     *         Fallback used only when {@link MainWindow#getPluginsMenu()} is
     *         unavailable:
     *         1. Searches through existing menus for one named "Plugins" or
     *         "Plugin"
     *         2. If found, returns the existing menu
     *         3. If not found, creates a new "Plugins" menu
     *         4. Attempts to insert the new menu before the "Help" menu if it
     *         exists
     *         5. Otherwise, appends the menu to the end of the menu bar
     */
    private JMenu findOrCreatePluginsMenu(JMenuBar menuBar) {
        // Look for existing "Plugins" menu
        for (int i = 0; i < menuBar.getMenuCount(); i++) {
            JMenu menu = menuBar.getMenu(i);
            if (menu != null && ("Plugins".equals(menu.getText()) || "Plugin".equals(menu.getText()))) {
                createdFallbackPluginsMenu = false;
                return menu;
            }
        }

        // Create new if not found, inserting before "Help" if possible
        JMenu pluginsMenu = new JMenu("Plugins");
        createdFallbackPluginsMenu = true;
        for (int i = 0; i < menuBar.getMenuCount(); i++) {
            JMenu menu = menuBar.getMenu(i);
            if (menu != null && "Help".equals(menu.getText())) {
                menuBar.add(pluginsMenu, i);
                return pluginsMenu;
            }
        }
        menuBar.add(pluginsMenu);
        return pluginsMenu;
    }

    /**
     * @return void
     * 
     *         This method displays a dialog for configuring the server port.
     *         1. It shows an input dialog with the current port as default value
     *         2. It validates the input is a valid integer
     *         3. It ensures the port is in the valid range (1024-65535)
     *         4. If the port differs from current port, it:
     *         - Updates the port configuration
     *         - Restarts the server on the new port
     *         5. It displays error messages for invalid input or out-of-range
     *         values
     * 
     *         Ports below 1024 are reserved and require root privileges.
     */
    private void showPortConfigDialog() {
        String input = JOptionPane.showInputDialog(mainWindow,
                "Enter Server Port (1024-65535):", String.valueOf(plugin.getCurrentPort()));

        if (input != null) {
            try {
                int newPort = Integer.parseInt(input.trim());
                if (newPort >= 1024 && newPort <= 65535) {
                    if (newPort != plugin.getCurrentPort()) {
                        plugin.updatePort(newPort);
                        plugin.restartServer();
                    }
                } else {
                    JOptionPane.showMessageDialog(mainWindow, "Port must be between 1024 and 65535",
                            "Ivalid Port", JOptionPane.ERROR_MESSAGE);
                }
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(mainWindow, "Invalid number format",
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    /**
     * @return void
     * 
     *         This method displays the current server status in a dialog.
     *         1. It checks whether the server is currently running
     *         2. It retrieves the configured port number
     *         3. It constructs the server URL if running (http://127.0.0.1:<port>/)
     *         4. It displays a dialog showing:
     *         - Status (Running/Stopped)
     *         - Port number
     *         - Server URL (or N/A if stopped)
     * 
     *         This provides users with quick access to connection information.
     */
    private void showServerStatus() {
        boolean running = plugin.isServerRunning();
        String status = running ? "Running" : "Stopped";
        String url = running ? "http://127.0.0.1:" + plugin.getCurrentPort() + "/" : "N/A";
        String bindAddress = plugin.getBindAddress();
        String displayAddress = bindAddress.indexOf(':') >= 0 ? "[" + bindAddress + "]" : bindAddress;
        String access = bindAddress.equals("127.0.0.1")
                ? "(local access only)"
                : "(all interfaces; unauthenticated HTTP)";
        String bindLabel = running && plugin.isBindAddressVerified()
                ? "Listening on: "
                : running ? "Configured bind (actual address unavailable): " : "Configured bind: ";

        JOptionPane.showMessageDialog(mainWindow,
                "Status: " + status + "\n" + bindLabel + displayAddress + " " + access + "\nPort: " + plugin.getCurrentPort()
                        + "\nLocal URL: " + url,
                "JADX AI MCP Server Status", JOptionPane.INFORMATION_MESSAGE);
    }

    private boolean confirmRemoteAccess() {
        Object[] options = { "Enable Remote Access", "Cancel" };
        int choice = JOptionPane.showOptionDialog(mainWindow,
                "<html>This exposes the open JADX workspace and its API over unauthenticated plain HTTP<br>"
                        + "to every network interface. Hosts that can reach this machine may read or modify<br>"
                        + "the workspace. Enable only on a trusted, isolated network. Continue?</html>",
                "Enable Remote Access?", JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE,
                null, options, options[1]);
        return choice == 0;
    }
}
