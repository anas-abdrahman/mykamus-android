package com.mynasmah.mykamus.data.model

/** One suggested word, as the index returns it. */
class Suggestion(var suggestion: String) {

    var body: String
        get() = suggestion
        set(value) { suggestion = value }

}
