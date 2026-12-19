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
@Table(name = "links")
public class TaskLink {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(name = "id", nullable = false, updatable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "task_id", nullable = false, updatable = false)
	private Task task;

	@Column(name = "label", columnDefinition = "text")
	private String label;

	@Column(name = "url", nullable = false, columnDefinition = "text")
	private String url;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected TaskLink() {
	}

	public TaskLink(Task task, String label, String url) {
		this.task = task;
		this.label = label;
		this.url = url;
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

	public Task getTask() {
		return task;
	}

	public String getLabel() {
		return label;
	}

	public String getUrl() {
		return url;
	}
}
