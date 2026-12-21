@api @regression
Feature: Practice site availability
  HTTP checks that need no browser, so they run in a fraction of the time of a UI scenario.

  Scenario Outline: The <page> page is online
    When I send a GET request to "<path>"
    Then the response is successful
    And the response body contains "<text>"

    Examples:
      | page      | path                       | text                      |
      | home      | /practice/                 | Test Automation Practice  |
      | login     | /practice/login            | Keep me logged in         |
      | dashboard | /practice/login/dashboard  | Login Flow Practice       |

  Scenario: An unknown page returns Not Found
    When I send a GET request to "/practice/no-such-page"
    Then the response status is 404
