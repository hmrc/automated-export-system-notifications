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

package uk.gov.hmrc.automatedexportsystemnotifications.controllers

import com.github.tomakehurst.wiremock.client.MappingBuilder
import com.github.tomakehurst.wiremock.client.WireMock.*
import org.apache.pekko.util.ByteString
import play.api.inject
import play.api.inject.guice.GuiceableModule
import play.api.mvc.Result
import play.api.test.{FakeRequest, Helpers}
import uk.gov.hmrc.automatedexportsystemnotifications.helpers.BaseISpec
import uk.gov.hmrc.automatedexportsystemnotifications.models.aesRequest.NotificationStatus

import java.time.format.DateTimeFormatter
import java.time.{Clock, Instant, LocalDateTime, ZoneOffset}
import scala.concurrent.Future
import scala.xml.{Elem, NodeSeq}

class NotificationControllerISpec extends BaseISpec:
  object TestData:
    val correlationId: String        = "correlationId"
    val instant:       Instant       = Instant.parse("2026-12-18T00:00:00Z")
    val dateTime:      LocalDateTime = LocalDateTime.parse("2026-12-18T00:00:00")

    val aesToken:       String = "aes-token"
    val aesBearerToken: String = s"Bearer $aesToken"

    val eisToken:       String = "eis-token"
    val eisBearerToken: String = s"Bearer $eisToken"

    val eori: String = "eori"
    val mrn:  String = "mrn"

    val notificationEndpoint: String = "/automated-export-system-notifications/notification"

    val ackNotificationXml: Elem =
      <AESDigitalNotification xmlns="http://www.hmrc.gsi.gov.uk/eis">
        <Header>
          <messageSender>NECA.XI</messageSender>
          <messageRecipient>{eori}</messageRecipient>
          <preparationDateTime>2026-07-21T10:00:00</preparationDateTime>
          <messageIdentification>f50929c4-39f5-4f33-8172-77a22588d</messageIdentification>
          <messageType>ACK</messageType>
          <correlationIdentifier>f50929c4-39f5-4f33-8172-77a22588d</correlationIdentifier>
        </Header>
        <Body>
          <messageCode>CC507C</messageCode>
          <actionCode>1</actionCode>
          <MRN>{mrn}</MRN>
        </Body>
      </AESDigitalNotification>

    val ie906NotificationXml: Elem =
      <AESDigitalNotification xmlns="http://www.hmrc.gsi.gov.uk/eis">
        <Header>
          <messageSender>NECA.XI</messageSender>
          <messageRecipient>{eori}</messageRecipient>
          <preparationDateTime>2026-07-21T10:00:00</preparationDateTime>
          <messageIdentification>f50929c4-39f5-4f33-8172-77a22588d</messageIdentification>
          <messageType>CD906C</messageType>
          <correlationIdentifier>f50929c4-39f5-4f33-8172-77a22588d</correlationIdentifier>
        </Header>
        <Body>
          <messageCode>CC507C</messageCode>
          <MRN>{mrn}</MRN>
          <FunctionalError>
            <errorPointer>Body.ExportOperation.MRN</errorPointer>
            <errorCode>90</errorCode>
            <errorReason>reason-1</errorReason>
            <originalAttributeValue>26GB123</originalAttributeValue>
          </FunctionalError>
          <FunctionalError>
            <errorPointer>Body.GoodsShipment.Consignment.ReferenceNumberUCRID</errorPointer>
            <errorCode>96</errorCode>
            <errorReason>reason-2</errorReason>
            <originalAttributeValue>DUCR001</originalAttributeValue>
          </FunctionalError>
          <FunctionalError>
            <errorPointer>Body.Unknown.Path</errorPointer>
            <errorCode>12345</errorCode>
            <errorReason>reason-3</errorReason>
          </FunctionalError>
        </Body>
      </AESDigitalNotification>
    end ie906NotificationXml

    val ie917NotificationXml: Elem =
      <AESDigitalNotification xmlns="http://www.hmrc.gsi.gov.uk/eis">
        <Header>
          <messageSender>NECA.XI</messageSender>
          <messageRecipient>{eori}</messageRecipient>
          <preparationDateTime>2026-07-21T10:00:00</preparationDateTime>
          <messageIdentification>f50929c4-39f5-4f33-8172-77a22588d</messageIdentification>
          <messageType>CD917C</messageType>
          <correlationIdentifier>{correlationId}</correlationIdentifier>
        </Header>
        <Body>
          <messageCode>CD917C</messageCode>
          <MRN>{mrn}</MRN>
          <XmlError>
            <errorPointer>Body.ExportOperation.MRN</errorPointer>
            <errorCode>13</errorCode>
            <errorText>reason-1</errorText>
            <originalAttributeValue>26GB123</originalAttributeValue>
          </XmlError>
          <XmlError>
            <errorPointer>Body.GoodsShipment.Consignment.ReferenceNumberUCRID</errorPointer>
            <errorCode>15</errorCode>
            <errorText>reason-2</errorText>
            <originalAttributeValue>DUCR001</originalAttributeValue>
          </XmlError>
          <XmlError>
            <errorPointer>Body.Unknown.Path</errorPointer>
            <errorCode>12345</errorCode>
            <errorText>reason-3</errorText>
          </XmlError>
        </Body>
      </AESDigitalNotification>
    end ie917NotificationXml

  end TestData

  def aesPostRequestMappingBuilder(xml: Elem): MappingBuilder =
    post(urlEqualTo("/automated-export-system/notification"))
      .withHeader(Helpers.AUTHORIZATION, equalTo(TestData.aesBearerToken))
      .withHeader(Helpers.CONTENT_TYPE, equalTo(s"${Helpers.XML}; charset=utf-8"))
      .withRequestBody(equalToXml(xml.toString))

  override def config: Map[String, Any] =
    super.config ++
      Map(
        "microservice.services.aes.bearer-token"          -> TestData.aesToken,
        "microservice.services.eis-response.bearer-token" -> TestData.eisToken
      )

  override def bindingOverrides: Seq[GuiceableModule] =
    super.bindingOverrides ++ Seq(
      inject.bind[Clock].toInstance(Clock.fixed(TestData.instant, ZoneOffset.UTC))
    )

  "NotificationController" - {

    "should handle an incoming POST request to the /notification endpoint" - {

      "and return a 204 response" - {

        "when the request contains an XML ACK body" - {

          "and the notification is sent successfully to AES" in {
            val notificationPayloadXml: Elem =
              <notification>
                <correlationId>{TestData.correlationId}</correlationId>
                <eori>{TestData.eori}</eori>
                <mrn>{TestData.mrn}</mrn>
                <dateCreated>{TestData.dateTime.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)}</dateCreated>
                <status>{NotificationStatus.Accepted.value}</status>
              </notification>

            stubFor(
              aesPostRequestMappingBuilder(notificationPayloadXml)
                .willReturn(
                  aResponse()
                    .withStatus(Helpers.NO_CONTENT)
                )
            )

            val request: FakeRequest[NodeSeq] =
              FakeRequest(Helpers.POST, TestData.notificationEndpoint)
                .withHeaders(
                  "X-Correlation-Id"    -> TestData.correlationId,
                  Helpers.AUTHORIZATION -> TestData.eisBearerToken
                )
                .withBody(TestData.ackNotificationXml)

            val result: Future[Result] = Helpers.route(app, request).value

            Helpers.status(result)         shouldBe Helpers.NO_CONTENT
            Helpers.contentType(result)    shouldBe None
            Helpers.contentAsBytes(result) shouldBe ByteString.empty
          }
        }

        "when the request contains an XML IE906 body" - {

          "and the notification is sent successfully to AES" in {
            val notificationPayloadXml: Elem =
              <notification>
                <correlationId>{TestData.correlationId}</correlationId>
                <eori>{TestData.eori}</eori>
                <mrn>{TestData.mrn}</mrn>
                <dateCreated>{TestData.dateTime.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)}</dateCreated>
                <status>{NotificationStatus.Rejected.value}</status>
                <errors>
                  <error>
                    <code>UNKNOWN_MRN</code>
                    <description>MRN not found</description>
                    <path>Body.ExportOperation.MRN</path>
                  </error>
                  <error>
                    <code>DIVERSION_REJECTED_INVALID_DECLARATION</code>
                    <description>Invalid declaration</description>
                    <path>Body.GoodsShipment.Consignment.ReferenceNumberUCRID</path>
                  </error>
                  <error>
                    <code>UNKNOWN_ERROR</code>
                    <description>Something went wrong</description>
                    <path>Body.Unknown.Path</path>
                  </error>
                </errors>
              </notification>

            stubFor(
              aesPostRequestMappingBuilder(notificationPayloadXml)
                .willReturn(
                  aResponse()
                    .withStatus(Helpers.NO_CONTENT)
                )
            )

            val request: FakeRequest[NodeSeq] =
              FakeRequest(Helpers.POST, TestData.notificationEndpoint)
                .withHeaders(
                  "X-Correlation-Id"    -> TestData.correlationId,
                  Helpers.AUTHORIZATION -> TestData.eisBearerToken
                )
                .withBody(TestData.ie906NotificationXml)

            val result: Future[Result] = Helpers.route(app, request).value

            Helpers.status(result)         shouldBe Helpers.NO_CONTENT
            Helpers.contentType(result)    shouldBe None
            Helpers.contentAsBytes(result) shouldBe ByteString.empty
          }
        }

        "when the request contains an XML IE917 body" - {

          "and the notification is sent successfully to AES" in {
            val notificationPayloadXml: Elem =
              <notification>
                <correlationId>{TestData.correlationId}</correlationId>
                <eori>{TestData.eori}</eori>
                <mrn>{TestData.mrn}</mrn>
                <dateCreated>{TestData.dateTime.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)}</dateCreated>
                <status>{NotificationStatus.Rejected.value}</status>
                <errors>
                  <error>
                    <code>MISSING</code>
                    <description>A mandatory field has not been provided.</description>
                    <path>Body.ExportOperation.MRN</path>
                  </error>
                  <error>
                    <code>NOT_SUPPORTED_IN_POSITION</code>
                    <description>The field or value is not valid in this part of the message.</description>
                    <path>Body.GoodsShipment.Consignment.ReferenceNumberUCRID</path>
                  </error>
                  <error>
                    <code>UNKNOWN_ERROR</code>
                    <description>Something went wrong</description>
                    <path>Body.Unknown.Path</path>
                  </error>
                </errors>
              </notification>

            stubFor(
              aesPostRequestMappingBuilder(notificationPayloadXml)
                .willReturn(
                  aResponse()
                    .withStatus(Helpers.NO_CONTENT)
                )
            )

            val request: FakeRequest[NodeSeq] =
              FakeRequest(Helpers.POST, TestData.notificationEndpoint)
                .withHeaders(
                  "X-Correlation-Id"    -> TestData.correlationId,
                  Helpers.AUTHORIZATION -> TestData.eisBearerToken
                )
                .withBody(TestData.ie917NotificationXml)

            val result: Future[Result] = Helpers.route(app, request).value

            Helpers.status(result)         shouldBe Helpers.NO_CONTENT
            Helpers.contentType(result)    shouldBe None
            Helpers.contentAsBytes(result) shouldBe ByteString.empty
          }
        }
      }
    }
  }
