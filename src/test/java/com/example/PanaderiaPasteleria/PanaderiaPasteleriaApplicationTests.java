package com.example.PanaderiaPasteleria;

import com.panaderia.app.PanaderiaApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

@SpringBootTest(classes = PanaderiaApplication.class)
@EnabledIfEnvironmentVariable(named="RUN_MYSQL_INTEGRATION",matches="true")
class PanaderiaPasteleriaApplicationTests {
    @Test void contextLoads() {}
}
