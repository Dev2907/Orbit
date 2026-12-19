package com.orbit.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "links")
public class EventLink {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@Column(name = "event_id", nullable = false, updatable = false)
	private UUID eventId;

	@Column(name = "label", columnDefinition = "text")
	private String label;

	@Column(name = "url", nullable = false, columnDefinition = "text")
	private String url;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected EventLink() {
	}

	public EventLink(Event event, String label, String url) {
		this.eventId = event.getId();
		this.label = label;
		this.url = url;
	}

	@PrePersist
	void setCreatedAtBeforeInsert() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}

	public UUID getId() {
		return id;
	}

	public UUID getEventId() {
		return eventId;
	}

	public String getLabel() {
		return label;
	}

	public String getUrl() {
		return url;
	}
}
