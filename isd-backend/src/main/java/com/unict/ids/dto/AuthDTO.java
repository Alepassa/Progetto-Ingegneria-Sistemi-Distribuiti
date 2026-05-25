package com.unict.ids.dto;

// serve solo per ricevere i dati di username, password e ruolo durante la registrazione e il login, non è necessario creare una classe completa con campi, costruttore, getter e setter, basta una record class che fornisce automaticamente tutto questo
public record AuthDTO(String username, String password, String role) {}