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

package uk.gov.hmrc.automatedexportsystemnotifications.parsers

import play.api.Logging
import uk.gov.hmrc.automatedexportsystemnotifications.models.requests.*

import scala.util.Try
import scala.xml.{Elem, Node, NodeSeq}

object EisPayloadXmlParser extends Logging:

  def parse(xmlString: String): Either[String, IncomingPayload] =
    Try(scala.xml.XML.loadString(xmlString)).toEither.left.map(_.getMessage).flatMap(parse)

  def parse(xml: NodeSeq): Either[String, IncomingPayload] =
    for
      header      <- Helpers.requiredNode(xml, "Header")
      body        <- Helpers.requiredNode(xml, "Body")
      messageType <- Helpers.requiredText(header, "messageType")

      payload <- messageType match
                   case "ACK"    => parseAck(xml, body).map(IncomingPayload.Ack.apply)
                   case "CD906C" => parseIE906(xml, body).map(IncomingPayload.IE906.apply)
                   case "CD917C" => parseIE917(xml, body).map(IncomingPayload.IE917.apply)
                   case other    => Left(s"Unsupported messageType: $other")
    yield payload

  def parseAck(root: NodeSeq, body: Node): Either[String, AckBody] =
    for
      actionCode <- Helpers.optionalText(body, "actionCode") match
                      case None    => Right(1)
                      case Some(s) => s.toIntOption.toRight(s"Field actionCode must be an Int, got: $s")
      mrn           <- Helpers.requiredText(body, "MRN")
      header        <- Helpers.requiredNode(root, "Header")
      eori          <- Helpers.requiredText(header, "messageRecipient")
      correlationId <- Helpers.requiredText(header, "correlationIdentifier")
    yield AckBody(ActionCode = actionCode, MRN = mrn, correlationId = correlationId, eori = eori)

  private def parseIE906(root: NodeSeq, body: Node): Either[String, IE906Body] =
    for
      mrn           <- Helpers.requiredText(body, "MRN")
      header        <- Helpers.requiredNode(root, "Header")
      eori          <- Helpers.requiredText(header, "messageRecipient")
      correlationId <- Helpers.requiredText(header, "correlationIdentifier")
      errors        <- parseFunctionalErrors(body \ "FunctionalError")
    yield IE906Body(MRN = mrn, eori = eori, correlationId = correlationId, FunctionalError = errors)

  private def parseIE917(root: NodeSeq, body: Node): Either[String, IE917Body] =
    for
      mrn           <- Helpers.requiredText(body, "MRN")
      header        <- Helpers.requiredNode(root, "Header")
      eori          <- Helpers.requiredText(header, "messageRecipient")
      correlationId <- Helpers.requiredText(header, "correlationIdentifier")
      errors        <- parseXmlErrors(body \ "XMLError")
    yield IE917Body(MRN = mrn, eori = eori, correlationId = correlationId, XmlError = errors)

  private def parseFunctionalErrors(nodes: Seq[Node]): Either[String, List[FunctionalError]] =
    Helpers.sequence(
      nodes.toList.map { n =>
        for code <- Helpers.requiredInt(n, "errorCode")
        yield FunctionalError(
          errorPointer = Helpers.optionalText(n, "errorPointer"),
          errorCode = code,
          errorReason = Helpers.optionalText(n, "errorReason"),
          originalAttribute = Helpers.optionalText(n, "originalAttributeValue")
        )
      }
    )

  private def parseXmlErrors(nodes: Seq[Node]): Either[String, List[XMLError]] =
    Helpers.sequence(
      nodes.toList.map { n =>
        for code <- Helpers.requiredInt(n, "errorCode")
        yield XMLError(
          errorPointer = Helpers.optionalText(n, "errorPointer"),
          errorCode = code,
          errorText = Helpers.optionalText(n, "errorText"),
          originalAttribute = Helpers.optionalText(n, "originalAttributeValue")
        )
      }
    )
