@dashboard @regression
Feature: Dashboard access
  What a user sees on the dashboard depends on their role.

  # These start already logged in: login.feature tests the login form itself
  Scenario: An admin sees the admin tools
    Given I am logged in as the admin user
    Then the dashboard shows that I am logged in
    And my role is "Admin"
    And I can see the admin tools

  Scenario: A student does not see the admin tools
    Given I am logged in as the student user
    Then my role is "Learner"
    And I cannot see the admin tools

  Scenario: The dashboard needs a login
    When I open the dashboard without logging in
    Then I see the login message "Please log in to see the dashboard."
    And the dashboard is not shown
