package com.github.konnov.apalache;

import at.forsyte.apalache.tla.lir.OperEx;
import at.forsyte.apalache.tla.lir.TlaEx;
import at.forsyte.apalache.tla.lir.ValEx;
import at.forsyte.apalache.tla.lir.oper.TlaArithOper;
import at.forsyte.apalache.tla.lir.values.TlaInt;
import at.forsyte.apalache.tla.typecomp.ScopedBuilder;
import at.forsyte.apalache.tla.typecomp.package$;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.math.BigInteger;
import java.util.List;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.ForAll;
import net.jqwik.api.Group;
import net.jqwik.api.Provide;
import net.jqwik.api.Property;
import scala.collection.Seq;
import scala.jdk.javaapi.CollectionConverters;
import scala.math.BigInt$;
import scalaz.IndexedStateT;

@Group
final class ArithmeticIrPropertiesTest {
  private static final ScopedBuilder TLA = new ScopedBuilder(true);
  private static final Method BUILD_INT = intBuilderMethod();

  @Property
  void subtractingTheSecondAddendReturnsTheFirst(@ForAll("additionThenSubtraction") ArithmeticCase generated) {
    var actual = evaluate(generated.expression());

    if (!actual.equals(generated.x())) {
      throw new AssertionError("(x + y) - y should evaluate to x, but got " + actual + " for " + generated);
    }
  }

  @Provide
  Arbitrary<ArithmeticCase> additionThenSubtraction() {
    var integers =
        Arbitraries.bigIntegers().between(BigInteger.valueOf(-1_000_000), BigInteger.valueOf(1_000_000));

    return Combinators.combine(integers, integers)
        .as((x, y) -> new ArithmeticCase(x, y, arithmeticExpression(x, y)));
  }

  private static BigInteger evaluate(TlaEx expression) {
    return switch (expression) {
      case ValEx value -> evaluateValue(value);
      case OperEx operation -> evaluateOperation(operation);
      default -> throw new IllegalArgumentException("Unsupported arithmetic expression: " + expression);
    };
  }

  private static BigInteger evaluateValue(ValEx value) {
    return switch (value.value()) {
      case TlaInt integer -> integer.value().bigInteger();
      default -> throw new IllegalArgumentException("Unsupported value: " + value);
    };
  }

  private static BigInteger evaluateOperation(OperEx operation) {
    var args = asJava(operation.args());
    return switch (operation.oper()) {
      case TlaArithOper.plus$ _ -> evaluate(args.get(0)).add(evaluate(args.get(1)));
      case TlaArithOper.minus$ _ -> evaluate(args.get(0)).subtract(evaluate(args.get(1)));
      default -> throw new IllegalArgumentException("Unsupported operator: " + operation.oper().name());
    };
  }

  @SuppressWarnings({"rawtypes", "unchecked"})
  private static TlaEx arithmeticExpression(BigInteger x, BigInteger y) {
    var addition = TLA.plus(integer(x), integer(y));
    var subtraction = TLA.minus(addition, integer(y));
    return (TlaEx) package$.MODULE$.build(subtraction);
  }

  private static IndexedStateT integer(BigInteger value) {
    try {
      return (IndexedStateT) BUILD_INT.invoke(TLA, BigInt$.MODULE$.apply(value));
    } catch (IllegalAccessException e) {
      throw new IllegalStateException("Cannot access Apalache integer builder", e);
    } catch (InvocationTargetException e) {
      throw new IllegalArgumentException("Cannot build Apalache integer literal: " + value, e.getCause());
    }
  }

  private static Method intBuilderMethod() {
    try {
      return ScopedBuilder.class.getMethod("int", scala.math.BigInt.class);
    } catch (NoSuchMethodException e) {
      throw new ExceptionInInitializerError(e);
    }
  }

  private static <T> List<T> asJava(Seq<T> values) {
    return CollectionConverters.asJava(values);
  }

  private record ArithmeticCase(BigInteger x, BigInteger y, TlaEx expression) {}
}
