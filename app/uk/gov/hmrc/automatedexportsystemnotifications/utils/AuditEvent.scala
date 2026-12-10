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

import play.api.libs.json.{JsObject, Json}
import uk.gov.hmrc.automatedexportsystemnotifications.models.aesRequest.NotificationPayload
import uk.gov.hmrc.automatedexportsystemnotifications.models.requests.IncomingPayload
import uk.gov.hmrc.play.audit.model.ExtendedDataEvent

import java.time.OffsetDateTime

final case class NotificationEvent(
  outcome:       NotificationEvent.Outcome,
  correlationId: String,
  eori:          String,
  mrn:           String,
  dateCreated:   OffsetDateTime,
  actionCode:    Option[Int],
  errors:        List[String]
) {
  def auditType: String = outcome match {
    case NotificationEvent.Outcome.Success => "IE507NotificationSuccess"
    case NotificationEvent.Outcome.Failure => "IE507NotificationFailure"
  }

  def detail: JsObject = {
    val base = Json.obj(
      "correlationId" -> correlationId,
      "eori"          -> eori,
      "mrn"           -> mrn,
      "dateCreated"   -> dateCreated.toString
    )

    val withActionCode = actionCode.fold(base)(code => base + ("actionCode" -> Json.toJson(code)))

    if errors.nonEmpty then withActionCode + ("errors" -> Json.toJson(errors))
    else withActionCode
  }

  def toExtendedDataEvent: ExtendedDataEvent =
    ExtendedDataEvent(
      auditSource = "automated-export-system",
      auditType = auditType,
      auditProvider = Some("mdtp"),
      detail = detail
    )
}

object NotificationEvent {
  enum Outcome {
    case Success, Failure
  }

  def from(payload: IncomingPayload, notification: NotificationPayload): NotificationEvent = {
    val errors = notification.errors.toList.flatten.map(_.code)
    val failed = payload match {
      case IncomingPayload.Ack(_) => errors.nonEmpty
      case _                      => true
    }

    val actionCode = payload match {
      case IncomingPayload.Ack(ack) => Some(ack.ActionCode)
      case _                        => Some(2)
    }

    NotificationEvent(
      outcome = if failed then Outcome.Failure else Outcome.Success,
      correlationId = notification.correlationId,
      eori = notification.eori,
      mrn = notification.mrn,
      dateCreated = notification.dateCreated,
      actionCode = actionCode,
      errors = errors
    )
  }
}
