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

package uk.gov.hmrc.automatedexportsystemnotifications.services

import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{verify, when}
import org.scalatest.EitherValues
import play.api.libs.json.Json
import uk.gov.hmrc.automatedexportsystemnotifications.helpers.BaseSpec
import uk.gov.hmrc.automatedexportsystemnotifications.utils.NotificationEvent
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.play.audit.http.connector.AuditResult
import uk.gov.hmrc.play.audit.model.ExtendedDataEvent

import java.time.OffsetDateTime
import scala.concurrent.{ExecutionContext, Future}

class AuditingServiceSpec extends BaseSpec, EitherValues:
  trait Setup:
    val auditingService: AuditingService = new AuditingService(mockAuditConnector)
    def notificationEvent(
      outcome: NotificationEvent.Outcome,
      errors:  List[String]
    ): NotificationEvent =
      NotificationEvent(
        outcome = outcome,
        correlationId = "corr-123",
        eori = "GB123456789000",
        mrn = "26GB123456789ABCDE1",
        dateCreated = OffsetDateTime.parse("2026-08-12T10:15:30Z"),
        actionCode = Some(if outcome == NotificationEvent.Outcome.Success then 1 else 2),
        errors = errors
      )

  "AuditingService" - {
    "send a success event" in new Setup:
      when(mockAuditConnector.sendExtendedEvent(any[ExtendedDataEvent])(any[HeaderCarrier], any[ExecutionContext]))
        .thenReturn(Future.successful(AuditResult.Success))

      val event = notificationEvent(NotificationEvent.Outcome.Success, Nil)

      auditingService.sendAuditEvent(event).futureValue shouldBe AuditResult.Success

      val captor = ArgumentCaptor.forClass(classOf[ExtendedDataEvent])
      verify(mockAuditConnector).sendExtendedEvent(captor.capture())(any[HeaderCarrier], any[ExecutionContext])

      val sent = captor.getValue
      sent.auditSource   shouldBe "automated-export-system"
      sent.auditProvider shouldBe Some("mdtp")
      sent.auditType     shouldBe "IE507NotificationSuccess"
      sent.detail        shouldBe Json.obj(
        "correlationId" -> "corr-123",
        "eori"          -> "GB123456789000",
        "mrn"           -> "26GB123456789ABCDE1",
        "dateCreated"   -> "2026-08-12T10:15:30Z",
        "actionCode"    -> 1
      )

    "send a failure event with errors" in new Setup:
      when(mockAuditConnector.sendExtendedEvent(any[ExtendedDataEvent])(any[HeaderCarrier], any[ExecutionContext]))
        .thenReturn(Future.successful(AuditResult.Success))

      val event = notificationEvent(
        NotificationEvent.Outcome.Failure,
        List("MISSING", "NOT_SUPPORTED_IN_POSITION")
      )

      auditingService.sendAuditEvent(event).futureValue shouldBe AuditResult.Success

      val captor = ArgumentCaptor.forClass(classOf[ExtendedDataEvent])
      verify(mockAuditConnector).sendExtendedEvent(captor.capture())(any[HeaderCarrier], any[ExecutionContext])

      val sent = captor.getValue
      sent.auditType shouldBe "IE507NotificationFailure"
      sent.detail    shouldBe Json.obj(
        "correlationId" -> "corr-123",
        "eori"          -> "GB123456789000",
        "mrn"           -> "26GB123456789ABCDE1",
        "dateCreated"   -> "2026-08-12T10:15:30Z",
        "actionCode"    -> 2,
        "errors"        -> Json.arr("MISSING", "NOT_SUPPORTED_IN_POSITION")
      )

    "return a connector failure" in new Setup:
      val failure = AuditResult.Failure("Audit unavailable")
      when(mockAuditConnector.sendExtendedEvent(any[ExtendedDataEvent])(any[HeaderCarrier], any[ExecutionContext]))
        .thenReturn(Future.successful(failure))

      val event = notificationEvent(NotificationEvent.Outcome.Success, Nil)

      auditingService.sendAuditEvent(event).futureValue shouldBe failure
  }
