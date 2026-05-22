package com.github.konnov.apalache;

import at.forsyte.apalache.io.annotations.store.package$;
import at.forsyte.apalache.tla.imp.SanyImporter;
import at.forsyte.apalache.tla.imp.src.SourceStore;
import at.forsyte.apalache.tla.lir.LetInEx;
import at.forsyte.apalache.tla.lir.OperEx;
import at.forsyte.apalache.tla.lir.TlaAssumeDecl;
import at.forsyte.apalache.tla.lir.TlaDecl;
import at.forsyte.apalache.tla.lir.TlaEx;
import at.forsyte.apalache.tla.lir.TlaModule;
import at.forsyte.apalache.tla.lir.TlaOperDecl;
import at.forsyte.apalache.tla.lir.TlaTheoremDecl;
import at.forsyte.apalache.tla.lir.src.SourceLocation;
import at.forsyte.apalache.tla.lir.oper.ApalacheInternalOper;
import at.forsyte.apalache.tla.lir.oper.ApalacheOper;
import at.forsyte.apalache.tla.lir.oper.Interpretation;
import at.forsyte.apalache.tla.lir.oper.TlaActionOper;
import at.forsyte.apalache.tla.lir.oper.TlaArithOper;
import at.forsyte.apalache.tla.lir.oper.TlaBoolOper;
import at.forsyte.apalache.tla.lir.oper.TlaControlOper;
import at.forsyte.apalache.tla.lir.oper.TlaFiniteSetOper;
import at.forsyte.apalache.tla.lir.oper.TlaFunOper;
import at.forsyte.apalache.tla.lir.oper.TlaOper;
import at.forsyte.apalache.tla.lir.oper.TlaSeqOper;
import at.forsyte.apalache.tla.lir.oper.TlaSetOper;
import at.forsyte.apalache.tla.lir.oper.TlaTempOper;
import at.forsyte.apalache.tla.lir.oper.VariantOper;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;
import scala.Tuple2;
import scala.collection.Seq;
import scala.jdk.javaapi.CollectionConverters;
import scala.jdk.javaapi.OptionConverters;

public final class OperatorStatsDemo {
  private static final String USER_OPERATOR_APPLICATION = "OPER_APP";

  private OperatorStatsDemo() {}

  public static void main(String[] args) {
    if (args.length != 1) {
      System.err.println("Usage: java ... " + OperatorStatsDemo.class.getName() + " <spec.tla>");
      System.exit(2);
    }

    var spec = Path.of(args[0]);
    if (!Files.isRegularFile(spec)) {
      System.err.printf("TLA+ specification not found: %s%n", spec);
      System.exit(2);
    }

    try {
      var sourceStore = new SourceStore();
      var importer = new SanyImporter(sourceStore, package$.MODULE$.createAnnotationStore());
      Tuple2<String, scala.collection.immutable.Map<String, TlaModule>> imported =
          importer.loadFromFile(spec.toFile());
      var rootModuleName = imported._1();
      var rootModule = imported._2().apply(rootModuleName);

      var stats = new Stats();
      visitRootModule(rootModule, spec.getFileName().toString(), rootModuleName, sourceStore, stats);
      printTable(rootModuleName, stats);
    } catch (Exception e) {
      System.err.printf("Failed to analyze %s: %s%n", spec, e.getMessage());
      System.exit(1);
    }
  }

  private static void visitRootModule(
      TlaModule module, String specFileName, String rootModuleName, SourceStore sourceStore, Stats stats) {
    asJava(module.declarations()).stream()
        .filter(declaration -> isFromInputFile(declaration, specFileName, rootModuleName, sourceStore))
        .forEach(declaration -> visitDeclaration(declaration, stats));
  }

  private static boolean isFromInputFile(
      TlaDecl declaration, String specFileName, String rootModuleName, SourceStore sourceStore) {
    return sourceLocation(sourceStore, declaration)
        .map(SourceLocation::filename)
        .map(Path::of)
        .map(Path::getFileName)
        .map(Path::toString)
        .filter(sourceName -> isInputSourceName(sourceName, specFileName, rootModuleName))
        .isPresent();
  }

  private static Optional<SourceLocation> sourceLocation(SourceStore sourceStore, TlaDecl declaration) {
    return OptionConverters.toJava(sourceStore.find(declaration.ID()));
  }

  private static boolean isInputSourceName(String sourceName, String specFileName, String rootModuleName) {
    return sourceName.equals(specFileName) || sourceName.equals(stripTlaExtension(specFileName))
        || sourceName.equals(rootModuleName);
  }

  private static void visitDeclaration(TlaDecl declaration, Stats stats) {
    switch (declaration) {
      case TlaOperDecl operDecl -> visitExpression(operDecl.body(), stats);
      case TlaAssumeDecl assumeDecl -> visitExpression(assumeDecl.body(), stats);
      case TlaTheoremDecl theoremDecl -> visitExpression(theoremDecl.body(), stats);
      default -> {
      }
    }
  }

  private static void visitExpression(TlaEx expression, Stats stats) {
    switch (expression) {
      case OperEx operEx -> {
        TlaOper operator = operEx.oper();
        if (!USER_OPERATOR_APPLICATION.equals(operator.name())) {
          stats.increment(classify(operator), operator.name());
        }

        asJava(operEx.args()).forEach(arg -> visitExpression(arg, stats));
      }
      case LetInEx letInEx -> {
        asJava(letInEx.decls()).forEach(localDecl -> visitDeclaration(localDecl, stats));
        visitExpression(letInEx.body(), stats);
      }
      default -> {
      }
    }
  }

  private static <T> List<T> asJava(Seq<T> values) {
    return CollectionConverters.asJava(values);
  }

  private static String stripTlaExtension(String fileName) {
    return fileName.endsWith(".tla") ? fileName.substring(0, fileName.length() - 4) : fileName;
  }

  private static String classify(TlaOper operator) {
    return switch (operator) {
      case TlaBoolOper _ -> "Boolean";
      case TlaArithOper _ -> "Arithmetic";
      case TlaSetOper _ -> "Set";
      case TlaFiniteSetOper _ -> "Finite set";
      case TlaFunOper _ -> "Function/tuple/record";
      case TlaSeqOper _ -> "Sequence";
      case TlaActionOper _ -> "Action";
      case TlaTempOper _ -> "Temporal";
      case TlaControlOper _ -> "Control";
      case ApalacheInternalOper _ -> "Apalache internal";
      case ApalacheOper _ -> "Apalache extension";
      case VariantOper _ -> "Variant";
      default -> {
        if (operator.interpretation() == Interpretation.Predefined()) {
          yield "Core";
        } else if (operator.interpretation() == Interpretation.StandardLib()) {
          yield "Standard module";
        } else {
          yield "Other";
        }
      }
    };
  }

  private static void printTable(String rootModuleName, Stats stats) {
    System.out.println("Root module: " + rootModuleName);
    System.out.println();
    System.out.printf("%-24s %-32s %s%n", "Kind", "Operator", "Count");
    System.out.printf("%-24s %-32s %s%n", "----", "--------", "-----");

    stats.counts.forEach(
        (key, count) -> System.out.printf("%-24s %-32s %d%n", key.kind(), key.operator(), count));
  }

  private record Key(String kind, String operator) implements Comparable<Key> {
    @Override
    public int compareTo(Key other) {
      int byKind = kind.compareTo(other.kind);
      return byKind != 0 ? byKind : operator.compareTo(other.operator);
    }
  }

  private static final class Stats {
    private final NavigableMap<Key, Integer> counts = new TreeMap<>();

    private void increment(String kind, String operator) {
      counts.merge(new Key(kind, operator), 1, Integer::sum);
    }
  }
}
