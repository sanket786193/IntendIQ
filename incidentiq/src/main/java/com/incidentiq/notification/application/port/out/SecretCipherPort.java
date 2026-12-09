package com.incidentiq.notification.application.port.out;

public interface SecretCipherPort {

    String encrypt(String plaintext);

    String decrypt(String cipherText);
}
