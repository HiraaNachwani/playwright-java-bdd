package org.thementorleague.pages;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.AriaRole;

public class DashboardPage extends BasePage {

    private final Locator loggedInUser;
    private final Locator role;
    private final Locator adminTools;
    private final Locator logoutButton;

    public DashboardPage(Page page) {
        super(page);
        loggedInUser = testId("dashboard-user");
        role = testId("dashboard-role");
        adminTools = page.getByRole(AriaRole.REGION, new Page.GetByRoleOptions().setName("Admin tools"));
        logoutButton = button("Log out");
    }

    /** Goes straight to the dashboard URL, without logging in first. */
    public void openDirectly() {
        navigateTo("/practice/login/dashboard");
    }

    public void logout() {
        logoutButton.click();
    }

    public Locator loggedInUser() {
        return loggedInUser;
    }

    public Locator role() {
        return role;
    }

    public Locator adminTools() {
        return adminTools;
    }
}
