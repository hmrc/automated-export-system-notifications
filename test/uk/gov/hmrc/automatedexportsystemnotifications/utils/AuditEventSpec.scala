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

package uk.gov.hmrc.automatedexportsystemnotifications.utils

import play.api.libs.json.Json
import uk.gov.hmrc.automatedexportsystemnotifications.helpers.BaseSpec
import uk.gov.hmrc.automatedexportsystemnotifications.models.aesRequest.{NotificationError, NotificationPayload, NotificationStatus}
import uk.gov.hmrc.automatedexportsystemnotifications.models.requests.{AckBody, IE906Body, IE917Body, IncomingPayload}

import java.time.OffsetDateTime

class AuditEventSpec extends BaseSpec:

  private val dateCreated = OffsetDateTime.parse("2026-08-12T10:15:30Z")
  private val eori        = "GB123456789000"
  private val mrn         = "26GB123456789ABCDE1"

  private def notification(errors: Option[List[NotificationError]]): NotificationPayload =
    NotificationPayload(
      correlationId = "correlationId",
      eori = eori,
      mrn = mrn,
      dateCreated = dateCreated,
      status = NotificationStatus.Rejected,
      errors = errors
    )

  private def error(code: String): NotificationError =
    NotificationError(code, None, None, None)

  private val ack: IncomingPayload.Ack =
    IncomingPayload.Ack(
      AckBody(
        ActionCode = 1,
        MRN = mrn,
        correlationId = "correlationId",
        eori = eori
      )
    )

  private val ie906: IncomingPayload.IE906 = IncomingPayload.IE906(
    IE906Body(
      MRN = mrn,
      eori = eori,
      correlationId = "correlationId",
      FunctionalError = Nil
    )
  )
  private val ie917: IncomingPayload.IE917 =
    IncomingPayload.IE917(
      IE917Body(
        MRN = mrn,
        eori = eori,
        correlationId = "correlationId",
        XmlError = Nil
      )
    )

  "NotificationEvent.from" - {
    "create a success event for an ACK without errors" in:
      val event = NotificationEvent.from(ack, notification(None))

      event.outcome   shouldBe NotificationEvent.Outcome.Success
      event.auditType shouldBe "IE507NotificationSuccess"
      event.detail    shouldBe Json.obj(
        "correlationId" -> "correlationId",
        "eori"          -> eori,
        "mrn"           -> mrn,
        "dateCreated"   -> "2026-08-12T10:15:30Z",
        "actionCode"    -> 1
      )

    "create a failure event for an ACK with errors" in:
      val event = NotificationEvent.from(ack, notification(Some(List(error("INVALID_MRN")))))

      event.outcome                              shouldBe NotificationEvent.Outcome.Failure
      event.auditType                            shouldBe "IE507NotificationFailure"
      (event.detail \ "errors").as[List[String]] shouldBe List("INVALID_MRN")

    "create failure events for IE906 and IE917 with mapped errors" in:
      val errors = List(error("MISSING"), error("UNKNOWN_ERROR"))

      List(ie906, ie917).foreach: payload =>
        val event = NotificationEvent.from(payload, notification(Some(errors)))

        event.outcome   shouldBe NotificationEvent.Outcome.Failure
        event.auditType shouldBe "IE507NotificationFailure"
        event.detail    shouldBe Json.obj(
          "correlationId" -> "correlationId",
          "eori"          -> eori,
          "mrn"           -> mrn,
          "dateCreated"   -> "2026-08-12T10:15:30Z",
          "actionCode"    -> 2,
          "errors"        -> Json.arr("MISSING", "UNKNOWN_ERROR")
        )

    "create failure events for IE906 and IE917 even with no errors" in:
      List(ie906, ie917).foreach: payload =>
        val event = NotificationEvent.from(payload, notification(Some(Nil)))

        event.outcome                         shouldBe NotificationEvent.Outcome.Failure
        event.auditType                       shouldBe "IE507NotificationFailure"
        (event.detail \ "actionCode").as[Int] shouldBe 2
        (event.detail \ "errors").toOption    shouldBe None
  }
