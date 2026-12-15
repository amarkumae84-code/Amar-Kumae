package com.example.character

enum class CharacterState(val displayLabel: String) {
    IDLE("Ready"),
    LISTENING("Listening"),
    THINKING("Thinking"),
    SPEAKING("Speaking"),
    HAPPY("Happy"),
    WAITING("Waiting"),
    ERROR("Attention"),
    OFFLINE("Standby")
}
