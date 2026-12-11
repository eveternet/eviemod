// Adapted from CaribouStonks by Siroz555. SPDX-License-Identifier: LGPL-3.0-only
package dev.eviemod.features.slayer;

import org.jspecify.annotations.Nullable;

enum ChiefType {
	WARRIOR("Warrior Wolf"),
	RANGER("Ranger Wolf"),
	HOWLING("Howling Wolf"),
	EXPLOSIVE("Explosive Wolf");

	private static final ChiefType[] VALUES = values();

	private final String displayName;

	ChiefType(String displayName) {
		this.displayName = displayName;
	}

	static @Nullable ChiefType fromName(String name) {
		for (ChiefType type : VALUES) {
			if (name.contains(type.displayName)) return type;
		}
		return null;
	}
}
