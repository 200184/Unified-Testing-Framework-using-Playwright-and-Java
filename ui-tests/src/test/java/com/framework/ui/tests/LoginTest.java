package com.framework.ui.tests;

import com.framework.core.config.Credentials;
import com.framework.ui.BaseUiTest;
import com.framework.ui.pages.DashboardPage;
import com.framework.ui.pages.LoginPage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

@Tag("ui")
@DisplayName("Login")
class LoginTest extends BaseUiTest {

    @Test
    @Tag("smoke")
    @DisplayName("valid credentials open the dashboard")
    @Tag("TC-001")
    @Tag("read")
    void validLoginShowsDashboard() {
        Credentials creds = Credentials.forTarget();
        open("/login");
        DashboardPage dashboard = new LoginPage(page())
                .enterUsername(creds.username())
                .enterPassword(creds.password())
                .submitExpectingSuccess();

        assertThat(dashboard.welcomeHeading()).containsText("Welcome, " + creds.username());
    }

    @Test
    @Tag("regression")
    @DisplayName("invalid credentials show an error and stay on the login page")
    @Tag("TC-003")
    void invalidLoginShowsError() {
        open("/login");
        LoginPage login = new LoginPage(page())
                .enterUsername("nobody")
                .enterPassword("wrong-password")
                .submitExpectingFailure();

        assertThat(login.errorMessage()).isVisible();
        assertThat(login.errorMessage()).containsText("invalid");
        org.junit.jupiter.api.Assertions.assertEquals("/login", login.currentPath());
    }

    @Test
    @Tag("regression")
    @DisplayName("logout returns to the login page")
    void logoutReturnsToLogin() {
        Credentials creds = Credentials.forTarget();
        open("/login");
        DashboardPage dashboard = new LoginPage(page())
                .enterUsername(creds.username())
                .enterPassword(creds.password())
                .submitExpectingSuccess();

        LoginPage login = dashboard.logout();
        assertThat(login.errorMessage()).isHidden();
        org.junit.jupiter.api.Assertions.assertEquals("/login", login.currentPath());
    }
}
