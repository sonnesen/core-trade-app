package com.sonnesen.coretrade.customers;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

// Em dev/produção o schema já existe (dev-infrastructure/postgres/init/01-create-schemas.sql) e
// o Flyway não tem permissão para criá-lo; no container de teste o banco nasce vazio, então
// liberamos a criação do schema só aqui.
@SpringBootTest(properties = "spring.flyway.create-schemas=true")
@Import(TestcontainersConfiguration.class)
class CustomerServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
