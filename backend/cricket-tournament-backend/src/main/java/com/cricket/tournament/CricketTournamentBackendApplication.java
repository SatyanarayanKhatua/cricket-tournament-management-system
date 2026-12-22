package com.cricket.tournament;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CricketTournamentBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(CricketTournamentBackendApplication.class, args);
	}

}
