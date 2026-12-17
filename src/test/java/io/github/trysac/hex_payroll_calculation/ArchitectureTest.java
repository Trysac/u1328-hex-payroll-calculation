package io.github.trysac.hex_payroll_calculation;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

/**
 * ArchUnit tests that enforce the hexagonal layer rules of this single Maven module.
 *
 * <p>The rule set mirrors u1327-archunit-hexagonal-ddd-rules: the domain is free of frameworks,
 * dependencies always point inward, ports are interfaces and adapters are never called by the
 * domain or the application.
 */
@AnalyzeClasses(packages = "io.github.trysac.hex_payroll_calculation")
class ArchitectureTest {

  private static final String BASE = "io.github.trysac.hex_payroll_calculation";

  /** Package prefixes the domain may never depend on: only the JDK is allowed. */
  private static final String[] DOMAIN_FORBIDDEN = {
    BASE + ".application",
    BASE + ".adapters",
    BASE + ".bootstrap",
    "org.springframework.",
    "org.apache.",
    "com.",
    "net."
  };

  /** Package prefixes the application may never depend on: only the domain is allowed. */
  private static final String[] APPLICATION_FORBIDDEN = {
    BASE + ".adapters", BASE + ".bootstrap", "org.springframework.", "org.apache.", "com.", "net."
  };

  private static boolean startsWithAny(String className, String[] prefixes) {
    for (String prefix : prefixes) {
      if (className.startsWith(prefix)) {
        return true;
      }
    }
    return false;
  }

  private static ArchCondition<JavaClass> dependOnNothingIn(String[] forbiddenPrefixes) {
    return new ArchCondition<JavaClass>("depend on nothing outside the allowed layers") {
      @Override
      public void check(JavaClass clazz, ConditionEvents events) {
        if (clazz.getName().endsWith("Test")) {
          // Test classes may use test frameworks such as jqwik.
          return;
        }
        for (Dependency dependency : clazz.getDirectDependenciesFromSelf()) {
          String target = dependency.getTargetClass().getName();
          if (startsWithAny(target, forbiddenPrefixes)) {
            events.add(
                SimpleConditionEvent.violated(
                    clazz, clazz.getName() + " depends on " + target + " in " + dependency));
          }
        }
      }
    };
  }

  @ArchTest
  static final ArchRule domainImportsNothingOutsideTheJdk =
      classes()
          .that()
          .resideInAPackage(BASE + ".domain..")
          .should(dependOnNothingIn(DOMAIN_FORBIDDEN));

  @ArchTest
  static final ArchRule applicationDependsOnlyOnDomain =
      classes()
          .that()
          .resideInAPackage(BASE + ".application..")
          .should(dependOnNothingIn(APPLICATION_FORBIDDEN));

  @ArchTest
  static final ArchRule portsAreInterfaces =
      classes()
          .that()
          .resideInAPackage(BASE + ".application.port..")
          .should(beInterfacesWhenTheyArePorts());

  @ArchTest
  static final ArchRule adaptersAreNeverCalledByDomainOrApplication =
      classes()
          .that()
          .resideInAnyPackage(BASE + ".domain..", BASE + ".application..")
          .should(notDependOnAdapters());

  private static ArchCondition<JavaClass> beInterfacesWhenTheyArePorts() {
    return new ArchCondition<JavaClass>("be interfaces when they are ports") {
      @Override
      public void check(JavaClass clazz, ConditionEvents events) {
        if (clazz.getEnclosingClass() != null) {
          // Nested records such as a port's Command and Result belong to the port contract.
          return;
        }
        if (!clazz.isInterface()) {
          events.add(
              SimpleConditionEvent.violated(clazz, clazz.getName() + " is not an interface"));
        }
      }
    };
  }

  private static ArchCondition<JavaClass> notDependOnAdapters() {
    return new ArchCondition<JavaClass>("not depend on adapters") {
      @Override
      public void check(JavaClass clazz, ConditionEvents events) {
        for (Dependency dependency : clazz.getDirectDependenciesFromSelf()) {
          String target = dependency.getTargetClass().getName();
          if (target.startsWith(BASE + ".adapters")) {
            events.add(
                SimpleConditionEvent.violated(
                    clazz, clazz.getName() + " depends on the adapter " + target));
          }
        }
      }
    };
  }
}
