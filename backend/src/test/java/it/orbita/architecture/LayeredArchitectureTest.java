package it.orbita.architecture;

import jakarta.persistence.Entity;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.repository.Repository;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Regole dei livelli dentro ogni modulo: controller -> service -> dao -> entity.
 * Le regole tra moduli sono verificate da Spring Modulith ({@code ModularityTests}).
 */
@AnalyzeClasses(packages = "it.orbita", importOptions = ImportOption.DoNotIncludeTests.class)
class LayeredArchitectureTest {

    @ArchTest
    static final ArchRule controllersUseOnlyServicesAndDtos = noClasses()
            .that()
            .resideInAPackage("..controller..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..dao..", "..entity..", "..service.impl..", "..mapper..")
            .because("i controller parlano solo con le interfacce dei service e con i DTO");

    @ArchTest
    static final ArchRule daosAreUsedOnlyByServiceImplementations = classes()
            .that()
            .resideInAPackage("..dao..")
            .should()
            .onlyBeAccessed()
            .byClassesThat()
            .resideInAnyPackage("..dao..", "..service.impl..")
            .because("l'accesso ai dati passa sempre da un service transazionale");

    @ArchTest
    static final ArchRule entitiesDoNotDependOnUpperLayers = noClasses()
            .that()
            .resideInAPackage("..entity..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..dto..", "..service..", "..controller..", "..dao..", "..mapper..");

    @ArchTest
    static final ArchRule dtosDoNotExposeEntities = noClasses()
            .that()
            .resideInAPackage("..dto..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..entity..", "..dao..", "..service..");

    @ArchTest
    static final ArchRule entitiesLiveInEntityPackages =
            classes().that().areAnnotatedWith(Entity.class).should().resideInAPackage("..entity..");

    @ArchTest
    static final ArchRule repositoriesLiveInDaoPackages = classes()
            .that()
            .areAssignableTo(Repository.class)
            .should()
            .resideInAPackage("..dao..")
            .andShould()
            .haveSimpleNameEndingWith("Repository");

    @ArchTest
    static final ArchRule controllersAreNamedAndPlaced = classes()
            .that()
            .areAnnotatedWith(RestController.class)
            .should()
            .resideInAPackage("..controller..")
            .andShould()
            .haveSimpleNameEndingWith("Controller");

    @ArchTest
    static final ArchRule serviceContractsAreInterfaces = classes()
            .that()
            .resideInAPackage("..service")
            .should()
            .beInterfaces()
            .because("il package service espone solo contratti; le implementazioni stanno in service.impl");

    @ArchTest
    static final ArchRule serviceImplementationsAreSpringServices = classes()
            .that()
            .resideInAPackage("..service.impl..")
            .and()
            .areTopLevelClasses()
            .should()
            .beAnnotatedWith(Service.class)
            .andShould()
            .haveSimpleNameEndingWith("ServiceImpl")
            .andShould()
            .notBePublic();

    @ArchTest
    static final ArchRule noFieldInjection =
            fields().should().notBeAnnotatedWith(Autowired.class).because("si usa l'iniezione da costruttore");
}
