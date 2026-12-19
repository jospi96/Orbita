package it.crm;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/** Fallisce se un modulo usa classi interne di un altro o se ci sono dipendenze circolari. */
class ModularityTests {

    private final ApplicationModules modules = ApplicationModules.of(CrmBackendApplication.class);

    @Test
    void verifiesModuleStructure() {
        modules.verify();
    }

    @Test
    void writesDocumentation() {
        new Documenter(modules).writeModulesAsPlantUml().writeIndividualModulesAsPlantUml();
    }
}
