package com.incidentiq;

import org.springframework.boot.SpringApplication;

public class TestIncidentIqApplication {

	public static void main(String[] args) {
		SpringApplication.from(IncidentIqApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
