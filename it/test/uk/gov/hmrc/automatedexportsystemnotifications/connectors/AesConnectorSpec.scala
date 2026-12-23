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

package uk.gov.hmrc.automatedexportsystemnotifications.connectors

import ch.qos.logback.classic.Level
import com.github.tomakehurst.wiremock.client.MappingBuilder
import com.github.tomakehurst.wiremock.client.WireMock.*
import play.api.test.Helpers
import uk.gov.hmrc.automatedexportsystemnotifications.errors.ConnectorError
import uk.gov.hmrc.automatedexportsystemnotifications.helpers.{BaseISpec, LogCapturing}
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.duration.DurationInt
import scala.xml.Elem

class AesConnectorSpec extends BaseISpec, LogCapturing:
  object TestData:
    val correlationId: String = "correlationId"

    val aesToken:       String = "token"
    val aesBearerToken: String = s"Bearer $aesToken"
  end TestData

  override def config: Map[String, Any] =
    super.config ++ Map("microservice.services.aes.bearer-token" -> TestData.aesToken)

  def aesPostRequestMappingBuilder(xml: Elem): MappingBuilder =
    post(urlEqualTo("/automated-export-system/notification"))
      .withHeader(Helpers.AUTHORIZATION, equalTo(TestData.aesBearerToken))
      .withHeader(Helpers.CONTENT_TYPE, equalTo(s"${Helpers.XML}; charset=utf-8"))
      .withRequestBody(equalToXml(xml.toString))

  override given patienceConfig: PatienceConfig = PatienceConfig(3000.millis, 15.millis)

  given hc: HeaderCarrier = HeaderCarrier()

  val aesConnector: AesConnector = app.injector.instanceOf

  "AesConnector" - {

    ".send" - {

      "should return nothing" - {

        "when the AES endpoint returns a 204 response with no content" in {
          val xml: Elem = <xml></xml>

          wireMockServer.stubFor(
            aesPostRequestMappingBuilder(xml)
              .willReturn(
                aResponse()
                  .withStatus(Helpers.NO_CONTENT)
              )
          )

          val result: Either[ConnectorError, Unit] =
            aesConnector
              .send(xml, TestData.correlationId)
              .value
              .futureValue

          result shouldBe Right(())
        }
      }

      "should return a ConnectorError and log a warning" - {

        "when the AES endpoint returns a response with a non-204 status" in {
          val xml: Elem = <xml></xml>

          wireMockServer.stubFor(
            aesPostRequestMappingBuilder(xml)
              .willReturn(
                aResponse()
                  .withStatus(Helpers.IM_A_TEAPOT)
              )
          )

          val connectorError: ConnectorError =
            ConnectorError.UnexpectedStatusError(
              Helpers.POST,
              s"http://$wireMockHost:$wireMockPort/automated-export-system/notification",
              Helpers.IM_A_TEAPOT
            )

          withLogCaptureFrom[AesConnector](Level.INFO) { events =>
            val result: ConnectorError =
              aesConnector.send(xml, TestData.correlationId).value.futureValue.left.value

            result shouldBe connectorError

            val logMessage: String =
              events
                .find(event => event.getLevel == Level.WARN)
                .map(_.getFormattedMessage)
                .filter(_.startsWith("AES request failed with unexpected status"))
                .getOrElse(fail("Expected WARN logging event not found"))

            logMessage shouldBe s"AES request failed with unexpected status: ${Helpers.IM_A_TEAPOT} " +
              s"method=${Helpers.POST} " +
              s"url=http://$wireMockHost:$wireMockPort/automated-export-system/notification " +
              s"correlationId=${TestData.correlationId} " +
              s"body="
          }
        }
      }
    }
  }
