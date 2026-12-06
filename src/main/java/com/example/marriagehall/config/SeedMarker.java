package com.example.marriagehall.config;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Remembers that the starter records were already added once, so deleted ones never come back. */
@Entity
@Table(name = "SeedMarker")
public class SeedMarker {

    @Id
    @Column(name = "MarkerKey", length = 100)
    private String key;

    public SeedMarker() {
    }

    public SeedMarker(String key) {
        this.key = key;
    }

    public String getKey() { return key; }
    public void setKey(String key) { this.key = key; }
}
