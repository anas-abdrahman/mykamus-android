package com.mynasmah.mykamus.data.model

import androidx.annotation.Keep

/**
 * Created by NASMAH on 8/24/2017.
 *
 * Bookmarks are stored as JSON written by Gson from these field names, so they are the saved-data
 * format: renaming one (or letting R8 rename it) orphans every user's bookmarks. KamusPersistenceTest
 * pins the names.
 */
@Keep
class Kamus {

   var id          : Int       = 0
   var arab_0      : String?   = null
   var arab_1      : String?   = null
   var arab_2      : String?   = null
   var melayu      : String?   = null
   var english     : String?   = null

   /**
    * The language page this word was bookmarked under (arab, melayu or english): a favorite belongs to ONE language, so the
    * Malay favorites and the Arabic favorites are separate lists. Only saved bookmarks have it (null on a search result and on
    * bookmarks saved by earlier versions, see BookmarkRepository). A new field: the older names are untouched.
    */
   var bahasa      : String?   = null

   /** A copy of this word for the favorites of [language]. */
   fun withLanguage(language: String): Kamus = Kamus().also {
       it.id = id; it.arab_0 = arab_0; it.arab_1 = arab_1; it.arab_2 = arab_2
       it.melayu = melayu; it.english = english; it.bahasa = language
   }


    override fun hashCode(): Int {

        val prime = 31
        val result = 1

        return prime * result + id
    }

    override fun equals(other: Any?): Boolean {

        if (this === other)
            return true
        if (other == null)
            return false
        if (javaClass != other.javaClass)
            return false

        val check = other as Kamus?

        return id == check!!.id

    }

    override fun toString(): String {
        return "Kamus [id=$id, arab_1=$arab_1, arab_2=$arab_2, melayu=$melayu, english=$english]"
    }
}
