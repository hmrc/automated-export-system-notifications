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
import org.mockito.ArgumentMatchers.{any, eq as eqTo}
import org.mockito.Mockito.verify
import org.scalatest.EitherValues
import play.api.libs.json.Json
import uk.gov.hmrc.automatedexportsystemnotifications.helpers.BaseSpec
import uk.gov.hmrc.automatedexportsystemnotifications.utils.NotificationEvent

import java.time.OffsetDateTime

class AuditingServiceSpec extends BaseSpec, EitherValues:

  trait Setup:

    val auditingService: AuditingService =
      new AuditingService(mockAuditConnector)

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
        actionCode = Some(
          if outcome == NotificationEvent.Outcome.Success then 1 else 2
        ),
        errors = errors
      )

  "AuditingService" - {

    "send a success event" in new Setup:

      val event = notificationEvent(
        NotificationEvent.Outcome.Success,
        Nil
      )

      val expectedDetail = Json.obj(
        "correlationId" -> "corr-123",
        "eori"          -> "GB123456789000",
        "mrn"           -> "26GB123456789ABCDE1",
        "dateCreated"   -> "2026-08-12T10:15:30Z",
        "actionCode"    -> 1
      )

      auditingService.sendAuditEvent(event)

      verify(mockAuditConnector)
        .sendExplicitAudit(
          eqTo("IE507NotificationSuccess"),
          eqTo(expectedDetail)
        )(any(), any())

    "send a failure event with errors" in new Setup:

      val event = notificationEvent(
        NotificationEvent.Outcome.Failure,
        List("MISSING", "NOT_SUPPORTED_IN_POSITION")
      )

      val expectedDetail = Json.obj(
        "correlationId" -> "corr-123",
        "eori"          -> "GB123456789000",
        "mrn"           -> "26GB123456789ABCDE1",
        "dateCreated"   -> "2026-08-12T10:15:30Z",
        "actionCode"    -> 2,
        "errors"        -> Json.arr(
          "MISSING",
          "NOT_SUPPORTED_IN_POSITION"
        )
      )

      auditingService.sendAuditEvent(event)

      verify(mockAuditConnector)
        .sendExplicitAudit(
          eqTo("IE507NotificationFailure"),
          eqTo(expectedDetail)
        )(any(), any())

    "omit actionCode when it is not provided" in new Setup:

      val event = notificationEvent(
        NotificationEvent.Outcome.Success,
        Nil
      ).copy(actionCode = None)

      val expectedDetail = Json.obj(
        "correlationId" -> "corr-123",
        "eori"          -> "GB123456789000",
        "mrn"           -> "26GB123456789ABCDE1",
        "dateCreated"   -> "2026-08-12T10:15:30Z"
      )

      auditingService.sendAuditEvent(event)

      verify(mockAuditConnector)
        .sendExplicitAudit(
          eqTo("IE507NotificationSuccess"),
          eqTo(expectedDetail)
        )(any(), any())
  }
