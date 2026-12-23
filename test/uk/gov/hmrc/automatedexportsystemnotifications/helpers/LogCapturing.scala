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

import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.classic.{Level, Logger}
import ch.qos.logback.core.read.ListAppender
import org.slf4j.LoggerFactory

import scala.collection.mutable
import scala.jdk.CollectionConverters.ListHasAsScala
import scala.reflect.ClassTag

trait LogCapturing:
  def withLogCaptureFrom[T](level: Level)(body: Iterable[ILoggingEvent] => Unit)(using ct: ClassTag[T]): Unit =
    val logger:        Logger = LoggerFactory.getLogger(ct.runtimeClass).asInstanceOf[Logger]
    val originalLevel: Level  = logger.getLevel

    val appender: ListAppender[ILoggingEvent] = ListAppender[ILoggingEvent]()
    appender.setContext(logger.getLoggerContext)
    appender.start()

    logger.setLevel(level)
    logger.addAppender(appender)

    try
      val events: mutable.Seq[ILoggingEvent] = appender.list.asScala

      body(events)
    finally
      logger.detachAppender(appender)
      appender.stop()
      logger.setLevel(originalLevel)
  end withLogCaptureFrom
