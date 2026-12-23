// This is an open source non-commercial project. Dear PVS-Studio, please check it.
// PVS-Studio Static Code Analyzer for C, C++ and C#: http://www.viva64.com

package com.ahli.galaxy.ui;

import org.eclipse.collections.api.block.HashingStrategy;

/**
 * Case-insensitive {@link HashingStrategy} for {@link String} keys matching {@link String#equalsIgnoreCase(String)}
 * without allocating lowercased copies.
 */
public enum CaseInsensitiveStringHashingStrategy implements HashingStrategy<String> {
	INSTANCE;
	
	@Override
	public int computeHashCode(final String object) {
		int h = 0;
		for (int i = 0, len = object.length(); i < len; ++i) {
			char c = object.charAt(i);
			if (c >= 'A' && c <= 'Z') {
				c = (char) (c + ('a' - 'A'));
			} else if (c >= 128) {
				c = Character.toLowerCase(Character.toUpperCase(c));
			}
			h = 31 * h + c;
		}
		return h;
	}
	
	@Override
	public boolean equals(final String object1, final String object2) {
		return object1 == object2 || object1.equalsIgnoreCase(object2);
	}
}
