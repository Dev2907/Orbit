package com.orbit.backend.entity;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

public class TaskTagId implements Serializable {
	private UUID taskId;
	private UUID tagId;

	public TaskTagId() {
	}

	public TaskTagId(UUID taskId, UUID tagId) {
		this.taskId = taskId;
		this.tagId = tagId;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof TaskTagId that)) {
			return false;
		}
		return Objects.equals(taskId, that.taskId) && Objects.equals(tagId, that.tagId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(taskId, tagId);
	}
}
