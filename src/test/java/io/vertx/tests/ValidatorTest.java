package io.vertx.tests;

import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.json.schema.*;
import io.vertx.json.schema.common.dsl.Schemas;
import io.vertx.junit5.Timeout;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.concurrent.TimeUnit;

import static io.vertx.json.schema.OutputFormat.Basic;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class ValidatorTest {

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testValidates() {
    final Validator validator = Validator.create(
      JsonSchema.of(new JsonObject().put("type", "number")),
      new JsonSchemaOptions()
        .setBaseUri("https://vertx.io")
        .setDraft(Draft.DRAFT201909));

    assertThat(validator.validate(7).getValid())
      .isEqualTo(true);

    assertThat(validator.validate("hello world").getValid())
      .isEqualTo(false);
  }

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testNumericKeywordsAsLongs() {
    final JsonObject schema = new JsonObject()
      .put("type", "object")
      .put("minProperties", 1L)
      .put("maxProperties", 2L)
      .put("properties", new JsonObject()
        .put("tags", new JsonObject()
          .put("type", "array")
          .put("minItems", 1L)
          .put("maxItems", 3L)
          .put("contains", new JsonObject().put("type", "string"))
          .put("minContains", 1L)
          .put("maxContains", 2L)));

    final Validator validator = Validator.create(
      JsonSchema.of(schema),
      new JsonSchemaOptions()
        .setBaseUri("https://vertx.io")
        .setDraft(Draft.DRAFT202012));

    assertThat(validator.validate(new JsonObject().put("tags", new JsonArray().add("a"))).getValid())
      .isEqualTo(true);

    // violations are still detected when the keyword value is a Long
    // minProperties
    assertThat(validator.validate(new JsonObject()).getValid())
      .isEqualTo(false);
    // minItems
    assertThat(validator.validate(new JsonObject().put("tags", new JsonArray())).getValid())
      .isEqualTo(false);
    // maxItems
    assertThat(validator.validate(new JsonObject().put("tags", new JsonArray().add("a").add("b").add("c").add("d"))).getValid())
      .isEqualTo(false);
    // maxContains
    assertThat(validator.validate(new JsonObject().put("tags", new JsonArray().add("a").add("b").add("c"))).getValid())
      .isEqualTo(false);
  }

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testContainsErrorsReportItemLocation() {
    final Validator validator = Validator.create(
      JsonSchema.of(new JsonObject()
        .put("type", "array")
        .put("contains", new JsonObject().put("type", "string"))
        .put("minContains", 1)),
      new JsonSchemaOptions()
        .setBaseUri("https://vertx.io")
        .setDraft(Draft.DRAFT202012)
        .setOutputFormat(Basic));

    final OutputUnit res = validator.validate(new JsonArray().add(1).add(2));

    assertThat(res.getValid()).isFalse();
    // each failing item is reported at its own location
    assertThat(res.getErrors())
      .anyMatch(e -> "#/0".equals(e.getInstanceLocation()))
      .anyMatch(e -> "#/1".equals(e.getInstanceLocation()));
  }

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testMaxPropertiesErrorMessage() {
    final Validator validator = Validator.create(
      JsonSchema.of(new JsonObject().put("type", "object").put("maxProperties", 1)),
      new JsonSchemaOptions()
        .setBaseUri("https://vertx.io")
        .setDraft(Draft.DRAFT202012)
        .setOutputFormat(Basic));

    final OutputUnit res = validator.validate(new JsonObject().put("a", 1).put("b", 2));

    assertThat(res.getValid()).isFalse();
    assertThat(res.getErrors())
      .anyMatch(e -> e.getError().contains("has more than 1 properties"));
  }

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testItemsBoundsErrorMessages() {
    final Validator validator = Validator.create(
      JsonSchema.of(new JsonObject().put("type", "array").put("minItems", 1).put("maxItems", 2)),
      new JsonSchemaOptions()
        .setBaseUri("https://vertx.io")
        .setDraft(Draft.DRAFT202012)
        .setOutputFormat(Basic));

    final OutputUnit tooMany = validator.validate(new JsonArray().add(1).add(2).add(3));
    assertThat(tooMany.getValid()).isFalse();
    assertThat(tooMany.getErrors())
      .anyMatch(e -> e.getError().contains("Array has too many items (3 > 2)"));

    final OutputUnit tooFew = validator.validate(new JsonArray());
    assertThat(tooFew.getValid()).isFalse();
    assertThat(tooFew.getErrors())
      .anyMatch(e -> e.getError().contains("Array has too few items (0 < 1)"));
  }

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testMaxContainsErrorMessage() {
    final Validator validator = Validator.create(
      JsonSchema.of(new JsonObject()
        .put("type", "array")
        .put("contains", new JsonObject().put("type", "string"))
        .put("minContains", 1)
        .put("maxContains", 2)),
      new JsonSchemaOptions()
        .setBaseUri("https://vertx.io")
        .setDraft(Draft.DRAFT202012)
        .setOutputFormat(Basic));

    final OutputUnit res = validator.validate(new JsonArray().add("a").add("b").add("c"));

    assertThat(res.getValid()).isFalse();
    // the message must reference the maxContains value, not minContains
    assertThat(res.getErrors())
      .anyMatch(e -> e.getError().contains("at most 2 items"));
  }

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testAdditionalItemsErrorKeywordLocation() {
    final Validator validator = Validator.create(
      JsonSchema.of(new JsonObject()
        .put("definitions", new JsonObject()
          .put("tuple", new JsonObject()
            .put("type", "array")
            .put("items", new JsonArray().add(new JsonObject().put("type", "string")))
            .put("additionalItems", new JsonObject().put("type", "string"))))
        .put("$ref", "#/definitions/tuple")),
      new JsonSchemaOptions()
        .setBaseUri("https://vertx.io")
        .setDraft(Draft.DRAFT7)
        .setOutputFormat(Basic));

    final OutputUnit res = validator.validate(new JsonArray().add("a").add(2));

    assertThat(res.getValid()).isFalse();
    // the keyword location is the dynamic path through $ref, like every other error
    assertThat(res.getErrors())
      .anyMatch(e -> "#/$ref/additionalItems".equals(e.getKeywordLocation()));
  }

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testThenErrorKeywordLocation() {
    final Validator validator = Validator.create(
      JsonSchema.of(new JsonObject()
        .put("if", new JsonObject().put("type", "string"))
        .put("then", new JsonObject().put("minLength", 5))),
      new JsonSchemaOptions()
        .setBaseUri("https://vertx.io")
        .setDraft(Draft.DRAFT202012)
        .setOutputFormat(Basic));

    final OutputUnit res = validator.validate("abc");

    assertThat(res.getValid()).isFalse();
    // a failing "then" schema is reported at /then, like a failing "else" is at /else
    assertThat(res.getErrors())
      .anyMatch(e -> "#/then".equals(e.getKeywordLocation()) && e.getError().contains("\"then\""));
  }

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testMultipleOfSmallNumbers() {
    final Validator thousandths = Validator.create(
      JsonSchema.of(new JsonObject().put("type", "number").put("multipleOf", 0.001)),
      new JsonSchemaOptions()
        .setBaseUri("https://vertx.io")
        .setDraft(Draft.DRAFT202012));

    for (double valid : new double[]{0.001, 0.002, 1.001, 1.01, 1.02, 123.456, 123456.789}) {
      assertThat(thousandths.validate(valid).getValid())
        .as("%s is a multiple of 0.001", valid)
        .isEqualTo(true);
    }
    for (double invalid : new double[]{1.0015, 0.0005}) {
      assertThat(thousandths.validate(invalid).getValid())
        .as("%s is not a multiple of 0.001", invalid)
        .isEqualTo(false);
    }

    // multiples smaller than a float ulp must still be enforced
    final Validator tenMillionths = Validator.create(
      JsonSchema.of(new JsonObject().put("type", "number").put("multipleOf", 0.0000001)),
      new JsonSchemaOptions()
        .setBaseUri("https://vertx.io")
        .setDraft(Draft.DRAFT202012));

    assertThat(tenMillionths.validate(0.0000002).getValid())
      .as("0.0000002 is a multiple of 0.0000001")
      .isEqualTo(true);
    assertThat(tenMillionths.validate(0.00000015).getValid())
      .as("0.00000015 is not a multiple of 0.0000001")
      .isEqualTo(false);
    assertThat(tenMillionths.validate(0.00000012345).getValid())
      .as("0.00000012345 is not a multiple of 0.0000001")
      .isEqualTo(false);
  }

  private static Validator multipleOf(Number value) {
    return Validator.create(
      JsonSchema.of(new JsonObject().put("type", "number").put("multipleOf", value)),
      new JsonSchemaOptions()
        .setBaseUri("https://vertx.io")
        .setDraft(Draft.DRAFT202012));
  }

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testMultipleOfFloat() {
    final Validator tenths = multipleOf(0.1);

    assertThat(tenths.validate(1.1f).getValid())
      .as("1.1f is a multiple of 0.1")
      .isEqualTo(true);
    assertThat(tenths.validate(1.15f).getValid())
      .as("1.15f is not a multiple of 0.1")
      .isEqualTo(false);
    assertThat(multipleOf(0.1f).validate(1.1).getValid())
      .as("1.1 is a multiple of 0.1f")
      .isEqualTo(true);
  }

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testMultipleOfBigNumbers() {
    final Validator thousandths = multipleOf(0.001);

    assertThat(thousandths.validate(new BigDecimal("1.001")).getValid())
      .as("BigDecimal 1.001 is a multiple of 0.001")
      .isEqualTo(true);
    assertThat(thousandths.validate(new BigDecimal("1.0015")).getValid())
      .as("BigDecimal 1.0015 is not a multiple of 0.001")
      .isEqualTo(false);

    final Validator tens = multipleOf(10);

    assertThat(tens.validate(new BigInteger("100000000000000000000")).getValid())
      .as("BigInteger 10^20 is a multiple of 10")
      .isEqualTo(true);
    assertThat(tens.validate(new BigInteger("100000000000000000001")).getValid())
      .as("BigInteger 10^20 + 1 is not a multiple of 10")
      .isEqualTo(false);
  }

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testMultipleOfLongGreaterThanDoublePrecision() {
    final Validator even = multipleOf(2);

    // 2^53 + 1 has no exact double representation
    assertThat(even.validate(9007199254740993L).getValid())
      .as("2^53 + 1 is not a multiple of 2")
      .isEqualTo(false);
    assertThat(even.validate(9007199254740994L).getValid())
      .as("2^53 + 2 is a multiple of 2")
      .isEqualTo(true);
    assertThat(multipleOf(2L).validate(7).getValid())
      .as("7 is not a multiple of 2")
      .isEqualTo(false);
  }

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testMultipleOfZeroAndNonFiniteValuesRaiseNoError() {
    final Validator zero = multipleOf(0);

    assertThat(zero.validate(new BigDecimal("1.5")).getValid())
      .as("BigDecimal instance with multipleOf 0")
      .isEqualTo(true);
    assertThat(zero.validate(3).getValid())
      .as("Integer instance with multipleOf 0")
      .isEqualTo(true);
    assertThat(multipleOf(0.0).validate(1.5).getValid())
      .as("Double instance with multipleOf 0.0")
      .isEqualTo(true);

    final Validator tenths = multipleOf(0.1);

    assertThat(tenths.validate(Double.POSITIVE_INFINITY).getValid())
      .as("positive infinity")
      .isEqualTo(true);
    assertThat(tenths.validate(Double.NaN).getValid())
      .as("NaN")
      .isEqualTo(true);
  }

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testAddsSchema() {
    final SchemaRepository repository = SchemaRepository
      .create(
        new JsonSchemaOptions()
          .setBaseUri("https://vertx.io")
          .setDraft(Draft.DRAFT201909));

    repository
      .dereference(JsonSchema.of(
        new JsonObject()
          .put("$id", "https://foo.bar/beep")
          .put("type", "boolean")))
      .dereference(JsonSchema.of(
        new JsonObject()
          .put("$id", "https://foo.bar/baz")
          .put("$ref", "/beep")));

    final Validator validator = repository.validator("https://foo.bar/baz");

    assertThat(validator.validate(true).getValid())
      .isEqualTo(true);
    assertThat(validator.validate("hello world").getValid())
      .isEqualTo(false);
  }

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testAddsSchemaWithSpecifiedId() {
    final SchemaRepository repository = SchemaRepository
      .create(
        new JsonSchemaOptions()
          .setBaseUri("https://vertx.io")
          .setDraft(Draft.DRAFT201909));

    repository
      .dereference(
        JsonSchema.of(
          new JsonObject()
            .put("$id", "https://foo.bar/beep")
            .put("type", "boolean")))
      .dereference(
        JsonSchema.of(
          new JsonObject()
            .put("$id", "https://foo.bar/baz")
            .put("$ref", "/beep")));

    final Validator validator = repository
      .validator("https://foo.bar/baz");


    assertThat(validator.validate(true).getValid())
      .isEqualTo(true);
    assertThat(validator.validate("hello world").getValid())
      .isEqualTo(false);
  }

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testValidateAllArrayEntriesWithNestedErrors() {
    final Validator validator = Validator.create(
      JsonSchema.of(
        new JsonObject()
          .put("type", "array")
          .put("items", new JsonObject()
            .put("name", new JsonObject().put("type", "string"))
            .put("email", new JsonObject().put("type", "string"))
            .put("required", new JsonArray().add("name").add("email")))),
      new JsonSchemaOptions()
        .setBaseUri("https://vertx.io")
        .setDraft(Draft.DRAFT201909)
        .setOutputFormat(Basic));

    final OutputUnit res = validator.validate(
      new JsonArray()
        .add(new JsonObject().put("name", "hello"))   // missing email
        .add(new JsonObject().put("email", "a@b.c"))  // missing name
    );

    assertThat(res.getValid()).isFalse();
    assertThat(res.getErrors().size()).isEqualTo(4);
    assertThat(res.getErrorType()).isEqualByComparingTo(OutputErrorType.MISSING_VALUE);
  }

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testValidateAllObjectPropertiesWithNestedErrors() {
    final Validator validator = Validator.create(
      JsonSchema.of(
        new JsonObject()
          .put("type", "object")
          .put("properties", new JsonObject()
            .put("name", new JsonObject().put("type", "string"))
            .put("email", new JsonObject().put("type", "string"))
            .put("number", new JsonObject().put("type", "number"))
            .put("required", new JsonArray().add("name").add("email").add("number")))),
      new JsonSchemaOptions()
        .setDraft(Draft.DRAFT201909)
        .setOutputFormat(Basic)
        .setBaseUri("https://vertx.io"));

    final OutputUnit res = validator.validate(
      new JsonObject()
        .put("name", "hello")
        .put("email", 5)      // invalid type
        .put("number", "Hello")   // invalid type
    );


    assertThat(res.getValid()).isFalse();
    assertThat(res.getErrors().size()).isEqualTo(4);
    assertThat(res.getErrorType()).isEqualByComparingTo(OutputErrorType.INVALID_VALUE);
  }

  @Test
  public void testRecursive() {
    final SchemaRepository repository = SchemaRepository
      .create(
        new JsonSchemaOptions()
          .setDraft(Draft.DRAFT4)
          .setOutputFormat(Basic)
          .setBaseUri("https://github.com/eclipse-vertx"));

    repository.dereference(
      "http://json-schema.org/draft-04/schema",
      JsonSchema.of(new JsonObject("{\n" +
        "    \"id\": \"http://json-schema.org/draft-04/schema#\",\n" +
        "    \"$schema\": \"http://json-schema.org/draft-04/schema#\",\n" +
        "    \"description\": \"Core schema meta-schema\",\n" +
        "    \"definitions\": {\n" +
        "        \"schemaArray\": {\n" +
        "            \"type\": \"array\",\n" +
        "            \"minItems\": 1,\n" +
        "            \"items\": { \"$ref\": \"#\" }\n" +
        "        },\n" +
        "        \"positiveInteger\": {\n" +
        "            \"type\": \"integer\",\n" +
        "            \"minimum\": 0\n" +
        "        },\n" +
        "        \"positiveIntegerDefault0\": {\n" +
        "            \"allOf\": [ { \"$ref\": \"#/definitions/positiveInteger\" }, { \"default\": 0 } ]\n" +
        "        },\n" +
        "        \"simpleTypes\": {\n" +
        "            \"enum\": [ \"array\", \"boolean\", \"integer\", \"null\", \"number\", \"object\", \"string\" ]\n" +
        "        },\n" +
        "        \"stringArray\": {\n" +
        "            \"type\": \"array\",\n" +
        "            \"items\": { \"type\": \"string\" },\n" +
        "            \"minItems\": 1,\n" +
        "            \"uniqueItems\": true\n" +
        "        }\n" +
        "    },\n" +
        "    \"type\": \"object\",\n" +
        "    \"properties\": {\n" +
        "        \"id\": {\n" +
        "            \"type\": \"string\"\n" +
        "        },\n" +
        "        \"$schema\": {\n" +
        "            \"type\": \"string\"\n" +
        "        },\n" +
        "        \"title\": {\n" +
        "            \"type\": \"string\"\n" +
        "        },\n" +
        "        \"description\": {\n" +
        "            \"type\": \"string\"\n" +
        "        },\n" +
        "        \"default\": {},\n" +
        "        \"multipleOf\": {\n" +
        "            \"type\": \"number\",\n" +
        "            \"minimum\": 0,\n" +
        "            \"exclusiveMinimum\": true\n" +
        "        },\n" +
        "        \"maximum\": {\n" +
        "            \"type\": \"number\"\n" +
        "        },\n" +
        "        \"exclusiveMaximum\": {\n" +
        "            \"type\": \"boolean\",\n" +
        "            \"default\": false\n" +
        "        },\n" +
        "        \"minimum\": {\n" +
        "            \"type\": \"number\"\n" +
        "        },\n" +
        "        \"exclusiveMinimum\": {\n" +
        "            \"type\": \"boolean\",\n" +
        "            \"default\": false\n" +
        "        },\n" +
        "        \"maxLength\": { \"$ref\": \"#/definitions/positiveInteger\" },\n" +
        "        \"minLength\": { \"$ref\": \"#/definitions/positiveIntegerDefault0\" },\n" +
        "        \"pattern\": {\n" +
        "            \"type\": \"string\",\n" +
        "            \"format\": \"regex\"\n" +
        "        },\n" +
        "        \"additionalItems\": {\n" +
        "            \"anyOf\": [\n" +
        "                { \"type\": \"boolean\" },\n" +
        "                { \"$ref\": \"#\" }\n" +
        "            ],\n" +
        "            \"default\": {}\n" +
        "        },\n" +
        "        \"items\": {\n" +
        "            \"anyOf\": [\n" +
        "                { \"$ref\": \"#\" },\n" +
        "                { \"$ref\": \"#/definitions/schemaArray\" }\n" +
        "            ],\n" +
        "            \"default\": {}\n" +
        "        },\n" +
        "        \"maxItems\": { \"$ref\": \"#/definitions/positiveInteger\" },\n" +
        "        \"minItems\": { \"$ref\": \"#/definitions/positiveIntegerDefault0\" },\n" +
        "        \"uniqueItems\": {\n" +
        "            \"type\": \"boolean\",\n" +
        "            \"default\": false\n" +
        "        },\n" +
        "        \"maxProperties\": { \"$ref\": \"#/definitions/positiveInteger\" },\n" +
        "        \"minProperties\": { \"$ref\": \"#/definitions/positiveIntegerDefault0\" },\n" +
        "        \"required\": { \"$ref\": \"#/definitions/stringArray\" },\n" +
        "        \"additionalProperties\": {\n" +
        "            \"anyOf\": [\n" +
        "                { \"type\": \"boolean\" },\n" +
        "                { \"$ref\": \"#\" }\n" +
        "            ],\n" +
        "            \"default\": {}\n" +
        "        },\n" +
        "        \"definitions\": {\n" +
        "            \"type\": \"object\",\n" +
        "            \"additionalProperties\": { \"$ref\": \"#\" },\n" +
        "            \"default\": {}\n" +
        "        },\n" +
        "        \"properties\": {\n" +
        "            \"type\": \"object\",\n" +
        "            \"additionalProperties\": { \"$ref\": \"#\" },\n" +
        "            \"default\": {}\n" +
        "        },\n" +
        "        \"patternProperties\": {\n" +
        "            \"type\": \"object\",\n" +
        "            \"additionalProperties\": { \"$ref\": \"#\" },\n" +
        "            \"default\": {}\n" +
        "        },\n" +
        "        \"dependencies\": {\n" +
        "            \"type\": \"object\",\n" +
        "            \"additionalProperties\": {\n" +
        "                \"anyOf\": [\n" +
        "                    { \"$ref\": \"#\" },\n" +
        "                    { \"$ref\": \"#/definitions/stringArray\" }\n" +
        "                ]\n" +
        "            }\n" +
        "        },\n" +
        "        \"enum\": {\n" +
        "            \"type\": \"array\",\n" +
        "            \"minItems\": 1,\n" +
        "            \"uniqueItems\": true\n" +
        "        },\n" +
        "        \"type\": {\n" +
        "            \"anyOf\": [\n" +
        "                { \"$ref\": \"#/definitions/simpleTypes\" },\n" +
        "                {\n" +
        "                    \"type\": \"array\",\n" +
        "                    \"items\": { \"$ref\": \"#/definitions/simpleTypes\" },\n" +
        "                    \"minItems\": 1,\n" +
        "                    \"uniqueItems\": true\n" +
        "                }\n" +
        "            ]\n" +
        "        },\n" +
        "        \"format\": { \"type\": \"string\" },\n" +
        "        \"allOf\": { \"$ref\": \"#/definitions/schemaArray\" },\n" +
        "        \"anyOf\": { \"$ref\": \"#/definitions/schemaArray\" },\n" +
        "        \"oneOf\": { \"$ref\": \"#/definitions/schemaArray\" },\n" +
        "        \"not\": { \"$ref\": \"#\" }\n" +
        "    },\n" +
        "    \"dependencies\": {\n" +
        "        \"exclusiveMaximum\": [ \"maximum\" ],\n" +
        "        \"exclusiveMinimum\": [ \"minimum\" ]\n" +
        "    },\n" +
        "    \"default\": {}\n" +
        "}\n")));

    final Validator validator = repository.validator("http://json-schema.org/draft-04/schema#");

    final OutputUnit res = validator.validate(
      new JsonObject("{\"definitions\":{\"foo\":{\"type\":\"integer\"}}}"));


    assertThat(res.getValid()).isTrue();
    assertThat(res.getErrorType()).isEqualByComparingTo(OutputErrorType.NONE);
  }

  @Test
  public void testQuotedProps() {

    final SchemaRepository repository = SchemaRepository
      .create(
        new JsonSchemaOptions()
          .setDraft(Draft.DRAFT4)
          .setOutputFormat(Basic)
          .setBaseUri("https://github.com/eclipse-vertx"));

    repository.dereference(
      "http://json-schema.org/draft-04/schema",
      JsonSchema.of(new JsonObject("{\n" +
        "    \"id\": \"http://json-schema.org/draft-04/schema#\",\n" +
        "    \"$schema\": \"http://json-schema.org/draft-04/schema#\",\n" +
        "    \"description\": \"Core schema meta-schema\",\n" +
        "    \"definitions\": {\n" +
        "        \"schemaArray\": {\n" +
        "            \"type\": \"array\",\n" +
        "            \"minItems\": 1,\n" +
        "            \"items\": { \"$ref\": \"#\" }\n" +
        "        },\n" +
        "        \"positiveInteger\": {\n" +
        "            \"type\": \"integer\",\n" +
        "            \"minimum\": 0\n" +
        "        },\n" +
        "        \"positiveIntegerDefault0\": {\n" +
        "            \"allOf\": [ { \"$ref\": \"#/definitions/positiveInteger\" }, { \"default\": 0 } ]\n" +
        "        },\n" +
        "        \"simpleTypes\": {\n" +
        "            \"enum\": [ \"array\", \"boolean\", \"integer\", \"null\", \"number\", \"object\", \"string\" ]\n" +
        "        },\n" +
        "        \"stringArray\": {\n" +
        "            \"type\": \"array\",\n" +
        "            \"items\": { \"type\": \"string\" },\n" +
        "            \"minItems\": 1,\n" +
        "            \"uniqueItems\": true\n" +
        "        }\n" +
        "    },\n" +
        "    \"type\": \"object\",\n" +
        "    \"properties\": {\n" +
        "        \"id\": {\n" +
        "            \"type\": \"string\"\n" +
        "        },\n" +
        "        \"$schema\": {\n" +
        "            \"type\": \"string\"\n" +
        "        },\n" +
        "        \"title\": {\n" +
        "            \"type\": \"string\"\n" +
        "        },\n" +
        "        \"description\": {\n" +
        "            \"type\": \"string\"\n" +
        "        },\n" +
        "        \"default\": {},\n" +
        "        \"multipleOf\": {\n" +
        "            \"type\": \"number\",\n" +
        "            \"minimum\": 0,\n" +
        "            \"exclusiveMinimum\": true\n" +
        "        },\n" +
        "        \"maximum\": {\n" +
        "            \"type\": \"number\"\n" +
        "        },\n" +
        "        \"exclusiveMaximum\": {\n" +
        "            \"type\": \"boolean\",\n" +
        "            \"default\": false\n" +
        "        },\n" +
        "        \"minimum\": {\n" +
        "            \"type\": \"number\"\n" +
        "        },\n" +
        "        \"exclusiveMinimum\": {\n" +
        "            \"type\": \"boolean\",\n" +
        "            \"default\": false\n" +
        "        },\n" +
        "        \"maxLength\": { \"$ref\": \"#/definitions/positiveInteger\" },\n" +
        "        \"minLength\": { \"$ref\": \"#/definitions/positiveIntegerDefault0\" },\n" +
        "        \"pattern\": {\n" +
        "            \"type\": \"string\",\n" +
        "            \"format\": \"regex\"\n" +
        "        },\n" +
        "        \"additionalItems\": {\n" +
        "            \"anyOf\": [\n" +
        "                { \"type\": \"boolean\" },\n" +
        "                { \"$ref\": \"#\" }\n" +
        "            ],\n" +
        "            \"default\": {}\n" +
        "        },\n" +
        "        \"items\": {\n" +
        "            \"anyOf\": [\n" +
        "                { \"$ref\": \"#\" },\n" +
        "                { \"$ref\": \"#/definitions/schemaArray\" }\n" +
        "            ],\n" +
        "            \"default\": {}\n" +
        "        },\n" +
        "        \"maxItems\": { \"$ref\": \"#/definitions/positiveInteger\" },\n" +
        "        \"minItems\": { \"$ref\": \"#/definitions/positiveIntegerDefault0\" },\n" +
        "        \"uniqueItems\": {\n" +
        "            \"type\": \"boolean\",\n" +
        "            \"default\": false\n" +
        "        },\n" +
        "        \"maxProperties\": { \"$ref\": \"#/definitions/positiveInteger\" },\n" +
        "        \"minProperties\": { \"$ref\": \"#/definitions/positiveIntegerDefault0\" },\n" +
        "        \"required\": { \"$ref\": \"#/definitions/stringArray\" },\n" +
        "        \"additionalProperties\": {\n" +
        "            \"anyOf\": [\n" +
        "                { \"type\": \"boolean\" },\n" +
        "                { \"$ref\": \"#\" }\n" +
        "            ],\n" +
        "            \"default\": {}\n" +
        "        },\n" +
        "        \"definitions\": {\n" +
        "            \"type\": \"object\",\n" +
        "            \"additionalProperties\": { \"$ref\": \"#\" },\n" +
        "            \"default\": {}\n" +
        "        },\n" +
        "        \"properties\": {\n" +
        "            \"type\": \"object\",\n" +
        "            \"additionalProperties\": { \"$ref\": \"#\" },\n" +
        "            \"default\": {}\n" +
        "        },\n" +
        "        \"patternProperties\": {\n" +
        "            \"type\": \"object\",\n" +
        "            \"additionalProperties\": { \"$ref\": \"#\" },\n" +
        "            \"default\": {}\n" +
        "        },\n" +
        "        \"dependencies\": {\n" +
        "            \"type\": \"object\",\n" +
        "            \"additionalProperties\": {\n" +
        "                \"anyOf\": [\n" +
        "                    { \"$ref\": \"#\" },\n" +
        "                    { \"$ref\": \"#/definitions/stringArray\" }\n" +
        "                ]\n" +
        "            }\n" +
        "        },\n" +
        "        \"enum\": {\n" +
        "            \"type\": \"array\",\n" +
        "            \"minItems\": 1,\n" +
        "            \"uniqueItems\": true\n" +
        "        },\n" +
        "        \"type\": {\n" +
        "            \"anyOf\": [\n" +
        "                { \"$ref\": \"#/definitions/simpleTypes\" },\n" +
        "                {\n" +
        "                    \"type\": \"array\",\n" +
        "                    \"items\": { \"$ref\": \"#/definitions/simpleTypes\" },\n" +
        "                    \"minItems\": 1,\n" +
        "                    \"uniqueItems\": true\n" +
        "                }\n" +
        "            ]\n" +
        "        },\n" +
        "        \"format\": { \"type\": \"string\" },\n" +
        "        \"allOf\": { \"$ref\": \"#/definitions/schemaArray\" },\n" +
        "        \"anyOf\": { \"$ref\": \"#/definitions/schemaArray\" },\n" +
        "        \"oneOf\": { \"$ref\": \"#/definitions/schemaArray\" },\n" +
        "        \"not\": { \"$ref\": \"#\" }\n" +
        "    },\n" +
        "    \"dependencies\": {\n" +
        "        \"exclusiveMaximum\": [ \"maximum\" ],\n" +
        "        \"exclusiveMinimum\": [ \"minimum\" ]\n" +
        "    },\n" +
        "    \"default\": {}\n" +
        "}\n")));

    final Validator validator = repository.validator(
      JsonSchema.of(
        new JsonObject("{\"properties\":{\"foo\\\"bar\":{\"$ref\":\"#/definitions/foo%22bar\"}},\"definitions\":{\"foo\\\"bar\":{\"type\":\"number\"}}}")));

    final OutputUnit res = validator.validate(
      new JsonObject("{\"definitions\":{\"foo\":{\"type\":\"integer\"}}}"));

    assertThat(res.getValid()).isTrue();
    assertThat(res.getErrorType()).isEqualByComparingTo(OutputErrorType.NONE);
  }

  @Test
  public void testWebValidationTest() {

    JsonObject schema = new JsonObject("{\"patternProperties\":{\"oneInteger\":{\"type\":\"integer\",\"$id\":\"urn:vertxschemas:2ea1a0cf-b474-43d0-8167-c2babeb52990\"},\"someIntegers\":{\"type\":\"array\",\"items\":{\"type\":\"integer\",\"$id\":\"urn:vertxschemas:dd85ddbb-e4b6-4cca-8f62-d635440de5b1\"},\"$id\":\"urn:vertxschemas:cfa6873d-c874-4537-a2aa-b6fc0a6ab061\"}},\"additionalProperties\":{\"type\":\"boolean\",\"$id\":\"urn:vertxschemas:135809d9-180b-40da-95a1-7e34caa32f80\"},\"type\":\"object\",\"properties\":{\"someNumbers\":{\"type\":\"array\",\"items\":{\"type\":\"number\",\"$id\":\"urn:vertxschemas:669a50a0-f3f1-4d1e-bb07-72ef8ac062a2\"},\"$id\":\"urn:vertxschemas:31baa881-3506-4b26-bd3b-94e3b9f6c4f9\"},\"oneNumber\":{\"type\":\"number\",\"$id\":\"urn:vertxschemas:43781a85-8ea3-45e3-8ac1-0056df19dde0\"}},\"$id\":\"urn:vertxschemas:ffcf420b-7600-4727-9bc1-4d3f541afcf9\"}");

    Validator validator = Validator.create(
      JsonSchema.of(schema),
      new JsonSchemaOptions().setDraft(Draft.DRAFT7).setBaseUri("app://app.com").setOutputFormat(OutputFormat.Flag));

    validator.validate(new JsonObject());

  }

  @Test
  @Timeout(value = 10, timeUnit = TimeUnit.SECONDS)
  public void testValidatorByRef() {
    final SchemaRepository repository = SchemaRepository
      .create(
        new JsonSchemaOptions()
          .setBaseUri("https://vertx.io")
          .setDraft(Draft.DRAFT201909)
          .setOutputFormat(OutputFormat.Basic));

    repository
      .dereference(JsonSchema.of(
        new JsonObject()
          .put("$id", "https://foo.bar/beep")
          .put("type", "boolean")))
      .dereference(JsonSchema.of(
        new JsonObject()
          .put("$id", "https://foo.bar/baz")
          .put("$ref", "/beep")));

    Validator validator = repository.validator("https://foo.bar/baz");

    assertThat(validator.validate(true).getValid())
      .isEqualTo(true);
    assertThat(validator.validate(true).getErrorType())
      .isEqualTo(OutputErrorType.NONE);
    assertThat(validator.validate("hello world").getValid())
      .isEqualTo(false);
    assertThat(validator.validate("hello world").getErrorType())
      .isEqualTo(OutputErrorType.INVALID_VALUE);
  }

  @Test
  public void testThrowErrorNoBaseUri() {
    JsonSchema dummySchema = JsonSchema.of(Schemas.stringSchema().toJson());
    NullPointerException exception = assertThrows(NullPointerException.class, () -> Validator.create(dummySchema,
      new JsonSchemaOptions()));
    assertThat(exception).hasMessage("'options.baseUri' cannot be null");
  }

  @Test
  public void testFormatValidatorIsPassed() {
    JsonSchemaOptions options =
      new JsonSchemaOptions().setBaseUri("https://vertx.io").setDraft(Draft.DRAFT202012).setOutputFormat(Basic);
    JsonSchema dummySchema = JsonSchema.of(Schemas.stringSchema().withKeyword("format", "noFoobar").toJson());

    OutputUnit ouSuccess = Validator.create(dummySchema, options).validate("foobar");
    assertThat(ouSuccess.getValid()).isTrue();

    JsonFormatValidator formatValidator = (instanceType, format, instance) -> {
      if (instanceType == "string" && "noFoobar".equals(format) && "foobar".equalsIgnoreCase(instance.toString())) {
        return "no foobar allowed";
      }
      return null;
    };
    OutputUnit ouFailed = Validator.create(dummySchema, options, formatValidator).validate("foobar");
    assertThat(ouFailed.getValid()).isFalse();
    assertThat(ouFailed.getErrors()).hasSize(1);
    assertThat(ouFailed.getErrors().get(0).getError()).isEqualTo("no foobar allowed");
  }
}
