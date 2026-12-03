package com.pivot.banking.debitcard;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Starts the debit card microservice. */
@SpringBootApplication
public class DebitCardServiceApplication {

  /** Boots the Spring application context. */
  public static void main(String[] args) {
    SpringApplication.run(DebitCardServiceApplication.class, args);
  }
}
