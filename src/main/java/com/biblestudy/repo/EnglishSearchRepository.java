package com.biblestudy.repo;

import com.biblestudy.model.Books;
import com.biblestudy.model.EnglishSearch;
import com.biblestudy.repo.BibleRepository.VerseRef;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

/**
 * The English search ({@link EnglishSearch}) over every verse of the BSB, built from the database on first use (about
 * a second) and kept in memory. It is built in the background when the app starts, so the first search is quick.
 */
@Repository
public class EnglishSearchRepository {

    private final JdbcTemplate jdbc;
    private volatile Index index;

    /** The search and, for each verse it knows by number, which verse that is. */
    private record Index(EnglishSearch search, List<VerseRef> refs) {
    }

    public EnglishSearchRepository(JdbcTemplate jdbc, BibleRepository bible) {
        this.jdbc = jdbc;   // BibleRepository: the database is built before this is used
    }

    @EventListener(ApplicationReadyEvent.class)
    public void warmUp() {
        Thread t = new Thread(this::index, "english-search-index");
        t.setDaemon(true);
        t.start();
    }

    public EnglishSearch search() {
        return index().search();
    }

    /** The verse with this number in the search. */
    public VerseRef ref(int verse) {
        return index().refs().get(verse);
    }

    private Index index() {
        Index i = index;
        if (i == null) {
            synchronized (this) {
                if (index == null) {
                    List<VerseRef> refs = new ArrayList<>();
                    List<String> texts = new ArrayList<>();
                    jdbc.query("SELECT book_id, chapter, verse, text FROM verses ORDER BY book_id, chapter, verse", rs -> {
                        refs.add(new VerseRef(Books.byId(rs.getInt(1)), rs.getInt(2), rs.getInt(3)));
                        texts.add(rs.getString(4));
                    });
                    index = new Index(new EnglishSearch(texts), List.copyOf(refs));
                }
                i = index;
            }
        }
        return i;
    }
}
