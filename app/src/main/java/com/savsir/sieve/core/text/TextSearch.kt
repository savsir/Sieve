package com.savsir.sieve.core.text

/** Folded words of a search box query; empty when there is nothing to search for. */
fun searchWords(query: String): List<String> = TextNormalizer.fold(query).split(' ').filter { it.isNotEmpty() }

/** Folds [fields] into one text to pass to [matchesSearch]. */
fun searchableText(fields: Iterable<String?>): String = TextNormalizer.fold(fields.filterNotNull().joinToString(" "))

/** True when every one of [words] occurs somewhere in [searchable], in any order. */
fun matchesSearch(searchable: String, words: List<String>): Boolean = words.all { it in searchable }
