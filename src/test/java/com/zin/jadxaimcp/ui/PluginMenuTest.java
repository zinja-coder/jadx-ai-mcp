package com.zin.jadxaimcp.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.awt.Component;

import javax.swing.Box;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.zin.jadxaimcp.JadxAIMCP;

class PluginMenuTest {

    @ParameterizedTest
    @CsvSource({
            "文件, 插件, 管理插件, 帮助",
            "檔案, 外掛程式, 管理外掛程式, 說明",
            "Файл, Плагины, Управление плагинами, Справка"
    })
    void attachesToNativeLocalizedPluginsMenuWithoutCreatingDuplicate(
            String fileLabel, String pluginsLabel, String manageLabel, String helpLabel) throws Exception {
        JMenuBar menuBar = new JMenuBar();
        JMenu fileMenu = new JMenu(fileLabel);
        JMenu nativePluginsMenu = new JMenu(pluginsLabel);
        nativePluginsMenu.add(new JMenuItem(manageLabel));
        JMenu helpMenu = new JMenu(helpLabel);
        menuBar.add(fileMenu);
        menuBar.add(nativePluginsMenu);
        menuBar.add(helpMenu);

        PluginMenu pluginMenu = new PluginMenu(null, () -> nativePluginsMenu, () -> menuBar, new JadxAIMCP());

        pluginMenu.addMenuItems();
        flushEdt();

        assertEquals(3, menuBar.getMenuCount(), "Must not create a duplicate top-level Plugins menu");
        assertSame(nativePluginsMenu, menuBar.getMenu(1));
        JMenu mcpSubmenu = findSubmenu(nativePluginsMenu, "JADX AI MCP Server");
        assertNotNull(mcpSubmenu, "Expected JADX AI MCP Server submenu under localized Plugins menu");
        assertEquals(2, nativePluginsMenu.getMenuComponentCount());

        pluginMenu.removeMenuItems();
        flushEdt();

        assertEquals(3, menuBar.getMenuCount(), "Cleanup must not create or remove native top-level menus");
        assertNull(findSubmenu(nativePluginsMenu, "JADX AI MCP Server"));
        assertEquals(1, nativePluginsMenu.getMenuComponentCount(),
                "Native Plugins menu items such as Manage plugins must remain intact");
    }

    @Test
    void fallbackReusesExistingEnglishPluginsMenuAndPreservesItOnRemove() throws Exception {
        JMenuBar menuBar = new JMenuBar();
        JMenu existingPlugins = new JMenu("Plugins");
        existingPlugins.add(new JMenuItem("Manage plugins"));
        menuBar.add(new JMenu("File"));
        menuBar.add(existingPlugins);
        menuBar.add(new JMenu("Help"));

        PluginMenu pluginMenu = new PluginMenu(null, () -> null, () -> menuBar, new JadxAIMCP());

        pluginMenu.addMenuItems();
        flushEdt();

        assertEquals(3, menuBar.getMenuCount());
        assertNotNull(findSubmenu(existingPlugins, "JADX AI MCP Server"));

        pluginMenu.removeMenuItems();
        flushEdt();

        assertEquals(3, menuBar.getMenuCount());
        assertSame(existingPlugins, menuBar.getMenu(1));
        assertNull(findSubmenu(existingPlugins, "JADX AI MCP Server"));
        assertEquals(1, existingPlugins.getMenuComponentCount());
    }

    @Test
    void fallbackHandlesNullMenuBarSlotsInsertsBeforeHelpAndCleansUpEmptyFallbackMenu() throws Exception {
        JMenuBar menuBar = new JMenuBar();
        menuBar.add(new JMenu("File"));
        // Non-JMenu component causes JMenuBar.getMenu(1) to return null
        menuBar.add(Box.createHorizontalGlue());
        JMenu helpMenu = new JMenu("Help");
        menuBar.add(helpMenu);

        PluginMenu pluginMenu = new PluginMenu(null, () -> null, () -> menuBar, new JadxAIMCP());

        pluginMenu.addMenuItems();
        flushEdt();

        assertEquals(4, menuBar.getComponentCount());
        JMenu fallbackPlugins = menuBar.getMenu(2);
        assertNotNull(fallbackPlugins, "Fallback Plugins menu should be inserted before Help");
        assertEquals("Plugins", fallbackPlugins.getText());
        assertSame(helpMenu, menuBar.getMenu(3));
        assertNotNull(findSubmenu(fallbackPlugins, "JADX AI MCP Server"));

        pluginMenu.removeMenuItems();
        flushEdt();

        assertEquals(3, menuBar.getComponentCount(),
                "Empty fallback Plugins menu created by the plugin should be removed on cleanup");
        assertSame(helpMenu, menuBar.getMenu(2));
    }

    @Test
    void callingAddMenuItemsTwiceDoesNotDuplicateSubmenu() throws Exception {
        JMenuBar menuBar = new JMenuBar();
        JMenu nativePluginsMenu = new JMenu("插件");
        menuBar.add(nativePluginsMenu);

        PluginMenu pluginMenu = new PluginMenu(null, () -> nativePluginsMenu, () -> menuBar, new JadxAIMCP());

        pluginMenu.addMenuItems();
        pluginMenu.addMenuItems();
        flushEdt();

        assertEquals(1, nativePluginsMenu.getMenuComponentCount());
        assertNotNull(findSubmenu(nativePluginsMenu, "JADX AI MCP Server"));
    }

    @Test
    void handlesMissingPluginsMenuAndMenuBarGracefully() throws Exception {
        PluginMenu pluginMenu = new PluginMenu(null, () -> null, () -> null, new JadxAIMCP());

        pluginMenu.addMenuItems();
        pluginMenu.removeMenuItems();
        flushEdt();
    }

    private static void flushEdt() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            // Drain pending invokeLater tasks on the EDT
        });
    }

    private static JMenu findSubmenu(JMenu parent, String title) {
        for (Component component : parent.getMenuComponents()) {
            if (component instanceof JMenu && title.equals(((JMenu) component).getText())) {
                return (JMenu) component;
            }
        }
        return null;
    }
}
