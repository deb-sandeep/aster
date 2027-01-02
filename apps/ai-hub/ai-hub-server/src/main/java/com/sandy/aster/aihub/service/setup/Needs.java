package com.sandy.aster.aihub.service.setup;

/** What a model must be able to do for a request. A model for speech can do nothing else. */
public enum Needs {
    TEXT,
    /** Text, and it reads images. */
    IMAGES,
    /** It writes down what was said. */
    SPEECH
}
