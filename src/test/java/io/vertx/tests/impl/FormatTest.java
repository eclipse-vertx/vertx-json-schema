/*
 * Copyright (c) 2011-2026 Contributors to the Eclipse Foundation
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0, or the Apache License, Version 2.0
 * which is available at https://www.apache.org/licenses/LICENSE-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0 OR Apache-2.0
 */
package io.vertx.tests.impl;

import io.vertx.json.schema.impl.Format;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class FormatTest {

  @ParameterizedTest
  @ValueSource(strings = {
    "23:59:60Z",
    "23:59:60z",
    "23:59:60",
    "23:59:60+00:00",
    "23:59:60-00:00",
    "01:29:60+01:30",
    "23:29:60+23:30",
    "15:59:60-08:00",
    "00:29:60-23:30",
    "01:29:60.123+01:30",
    "01:29:60+0130",
    "00:59:60+01"
  })
  void testValidLeapSecondTimes(String value) {
    assertThat(Format.fastFormat("time", value)).isTrue();
  }

  @ParameterizedTest
  @ValueSource(strings = {
    "22:59:60Z",
    "23:58:60Z",
    "22:59:60+00:00",
    "23:58:60+00:00",
    "23:59:60+01:00",
    "23:59:60+00:30",
    "23:59:60-01:00",
    "23:59:60-00:30",
    "24:00:60+00:01",
    "00:00:60+24:00",
    "00:59:60+01:60"
  })
  void testInvalidLeapSecondTimes(String value) {
    assertThat(Format.fastFormat("time", value)).isFalse();
  }
}
