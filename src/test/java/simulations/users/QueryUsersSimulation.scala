package simulations.users

import com.intuit.karate.gatling.PreDef.{karateFeature, karateProtocol}
import io.gatling.core.Predef.{Simulation, configuration, constantUsersPerSec, csv, openInjectionProfileFactory, scenario}

import scala.concurrent.duration.DurationInt
import scala.language.postfixOps

class QueryUsersSimulation extends Simulation {

  val feed = csv("integration/features/users/performance/data/queryUsers/queryUser.csv").circular

  val getQueryUser = scenario("Query Users")
    .feed(feed)
    .exec(karateFeature("classpath:integration/features/users/performance/feature/queryUsers.feature@performance=queryUser"))

  val protocol = karateProtocol(
  )

  protocol.runner.karateEnv("perf")
  setUp(
    getQueryUser.inject(
      constantUsersPerSec(3) during (20 seconds),
      constantUsersPerSec(4) during (20 seconds),
      constantUsersPerSec(5) during (20 seconds),
      constantUsersPerSec(6) during (20 seconds)
    ).protocols(protocol)
  ).maxDuration(5.minutes)
}
