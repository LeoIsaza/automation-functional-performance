@usersServices
Feature: Test API create User

  Background:
    * url urlUsers
    And def createUserBody = read('classpath:integration/features/users/functional/request/createUserBody.json')

  Scenario Outline: Create new user _ <case>
    Given path 'users'
    And header X-Channel = 'PUBLIC_SITE'
    And header X-Commerce = 'BANCO'
    * set createUserBody.name = <name>
    * set createUserBody.username = <username>
    * set createUserBody.email = <email>
    And request createUserBody
    When method POST
    Then status <expectedStatus>
    And match response.name == <name>
    And match response.username == <username>
    And match response.email == <email>

    Examples:
      | read('classpath:integration/features/users/functional/data/createUsers/createUser.json') |
