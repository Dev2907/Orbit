package com.orbit.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "task_tags")
@IdClass(TaskTagId.class)
public class TaskTag {

	@Id
	@Column(name = "task_id", nullable = false, updatable = false)
	private UUID taskId;

	@Id
	@Column(name = "tag_id", nullable = false, updatable = false)
	private UUID tagId;

	@Column(name = "calendar_id", nullable = false, updatable = false)
	private UUID calendarId;

	protected TaskTag() {
	}

	public TaskTag(UUID taskId, UUID tagId, UUID calendarId) {
		this.taskId = taskId;
		this.tagId = tagId;
		this.calendarId = calendarId;
	}
}
