/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package uk.gov.hmrc.automatedexportsystemnotifications.helpers

import org.scalatest.concurrent.ScalaFutures
import org.scalatest.freespec.AnyFreeSpecLike
import org.scalatest.matchers.should.Matchers
import org.scalatest.{EitherValues, OptionValues}
import org.scalatestplus.mockito.MockitoSugar
import org.scalatestplus.play.guice.GuiceOneAppPerSuite
import play.api.Application
import play.api.inject.guice.{GuiceApplicationBuilder, GuiceableModule}
import play.api.test.{DefaultAwaitTimeout, FutureAwaits}
import uk.gov.hmrc.http.test.WireMockSupport

trait BaseISpec
    extends AnyFreeSpecLike
    with Matchers
    with GuiceOneAppPerSuite
    with DefaultAwaitTimeout
    with FutureAwaits
    with ScalaFutures
    with OptionValues
    with EitherValues
    with MockitoSugar
    with WireMockSupport:
  def config: Map[String, Any] =
    Map(
      "microservice.services.aes.host" -> wireMockHost,
      "microservice.services.aes.port" -> wireMockPort,
      "auditing.consumer.baseUri.host" -> wireMockHost,
      "auditing.consumer.baseUri.port" -> wireMockPort,
      "metrics.enabled"                -> "false"
    )

  def bindingOverrides: Seq[GuiceableModule] = Seq.empty

  lazy val guiceApplicationBuilder: GuiceApplicationBuilder =
    GuiceApplicationBuilder()
      .configure(config)
      .overrides(bindingOverrides*)

  override lazy val app: Application =
    guiceApplicationBuilder.build()
