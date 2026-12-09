// SPDX-FileCopyrightText: 2026 The Code Humanizer for Java Authors
//
// SPDX-License-Identifier: Apache-2.0

class DefaultSwitch {
    int colon(int value) {
        switch (value) {
            case 0, 1:
                return value;
            default /* the fallback */:
                return -1;
        }
    }

    int arrow(int value) {
        return switch (value) {
            case 0 -> 1;
            default -> 2;
        };
    }
}
