Feature: Performance Test API Get Users

  Background:
    * url urlUsers
    * def util = Java.type('integration.Utils')

  @performance=queryUser
  Scenario: Performance Get User
    Given path 'users', __gatling.userId
    And header X-Channel = 'PUBLIC_SITE'
    And header X-Commerce = 'BANCO'
    When method GET
    Then status 200
    * util.guardarDatos( ' ______RESPONSE ' + karate.pretty(response))
    And match response.id != null
    And match response.name != null
