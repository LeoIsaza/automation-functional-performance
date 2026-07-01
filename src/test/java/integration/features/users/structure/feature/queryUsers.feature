@userServices
Feature: Test Structure Get Users

  Background:
    * url urlUsers

  Scenario Outline: Get user structure validation _ <case>
    Given path 'users', <userId>
    And header X-Channel = 'PUBLIC_SITE'
    And header X-Commerce = 'BANCO'
    When method GET
    Then status <expectedStatus>

    Examples:
      | read('classpath:integration/features/users/structure/data/queryUsers/queryUser.json') |
