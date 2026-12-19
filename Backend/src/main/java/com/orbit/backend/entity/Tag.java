package com.orbit.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "tags")
public class Tag {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "calendar_id", nullable = false, updatable = false)
	private OrbitCalendar calendar;

	@Column(name = "name", nullable = false, columnDefinition = "text")
	private String name;

	@Column(name = "color", columnDefinition = "text")
	private String color;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected Tag() {
	}

	public Tag(OrbitCalendar calendar, String name) {
		this.calendar = calendar;
		this.name = name;
	}

	@PrePersist
	void setCreatedAt() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}

	public UUID getId() {
		return id;
	}

	public OrbitCalendar getCalendar() {
		return calendar;
	}

	public String getName() {
		return name;
	}
}
