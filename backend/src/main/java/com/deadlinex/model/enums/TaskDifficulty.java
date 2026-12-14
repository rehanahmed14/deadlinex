package com.deadlinex.model.enums;

public enum TaskDifficulty {
    EASY(20),
    MEDIUM(50),
    HARD(80);

    private final int score;

    TaskDifficulty(int score) {
        this.score = score;
    }

    public int getScore() {
        return score;
    }
}
