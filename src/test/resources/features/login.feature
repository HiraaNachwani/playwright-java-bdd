@login @regression
Feature: Login
  Registered users can log in and out. Everyone else is told why they can't.

  Background:
    Given I am on the login page

  @smoke
  Scenario: Valid login shows the dashboard
    When I log in as the admin user
    Then the dashboard shows that I am logged in

  @smoke
  Scenario: Logging out returns to the login form
    When I log in as the admin user
    And I log out
    Then I see the login message "You have been logged out."
    And I can log in again

  Scenario: Both fields are required
    When I submit the empty login form
    Then I see the login errors:
      | Username is required. |
      | Password is required. |
    And the dashboard is not shown

  Scenario Outline: Login is refused for <reason>
    When I log in with username "<username>" and password "<password>"
    Then I see the login error "Incorrect username or password."
    And the dashboard is not shown

    Examples:
      | reason           | username | password       |
      | a wrong password | admin    | wrong-password |
      | an unknown user  | nobody   | any-password   |

  Scenario: A locked account cannot log in
    When I log in as the locked user
    Then I see the login error "This account is locked. Contact support."
    And the dashboard is not shown
