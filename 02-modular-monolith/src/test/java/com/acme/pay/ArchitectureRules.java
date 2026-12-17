package com.acme.pay;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "com.acme.pay")
class ArchitectureRules {

    @ArchTest
    static final ArchRule entities_stay_internal =
            classes().that().areAnnotatedWith(Entity.class)
                    .should().resideInAPackage("..internal..");

    @ArchTest
    static final ArchRule api_does_not_leak_entities =
            noClasses().that().resideOutsideOfPackages("..internal..", "..shared..")
                    .and().haveSimpleNameEndingWith("Api")
                    .should().dependOnClassesThat().areAnnotatedWith(Entity.class);

    @ArchTest
    static final ArchRule no_cross_module_repositories =
            noClasses().that().resideInAPackage("..payments..")
                    .should().dependOnClassesThat()
                    .resideInAnyPackage(
                            "..ledger.internal..",
                            "..fraud.internal..",
                            "..provider.internal..",
                            "..reporting.internal..",
                            "..notifications.internal.."
                    );

    @ArchTest
    static final ArchRule entities_must_declare_table_schema_matching_module =
            classes().that().areAnnotatedWith(Entity.class)
                    .should(haveTableSchemaMatchingModuleName());

    private static ArchCondition<JavaClass> haveTableSchemaMatchingModuleName() {
        return new ArchCondition<>("have @Table(schema = ...) matching its module package name") {
            @Override
            public void check(JavaClass item, ConditionEvents events) {
                String pkg = item.getPackageName(); // e.g. com.acme.pay.payments.internal
                String remainder = pkg.replace("com.acme.pay.", "");
                String expectedSchema = remainder.contains(".")
                        ? remainder.substring(0, remainder.indexOf('.'))
                        : remainder;

                if (!item.isAnnotatedWith(Table.class)) {
                    events.add(SimpleConditionEvent.violated(
                            item, item.getName() + " is missing @Table annotation"));
                    return;
                }

                Table tableAnnotation = item.getAnnotationOfType(Table.class);
                String actualSchema = tableAnnotation.schema();
                if (!expectedSchema.equals(actualSchema)) {
                    String msg = String.format("%s declares @Table(schema = \"%s\"), expected \"%s\"",
                            item.getName(), actualSchema, expectedSchema);
                    events.add(SimpleConditionEvent.violated(item, msg));
                }
            }
        };
    }
}
