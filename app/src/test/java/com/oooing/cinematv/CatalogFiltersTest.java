package com.oooing.cinematv;
import org.junit.Test;
import static org.junit.Assert.*;

public class CatalogFiltersTest {
    @Test public void usesWebsiteQueryContractForCombinedConditions(){
        CatalogFilters f=new CatalogFilters();f.toggleGenre("科幻",false);f.toggleGenre("动作",false);f.toggleGenre("恐怖",true);f.set("year","3");f.set("quality","4K");f.set("rrange","7.5_10");f.set("sort","score");f.set("imdb","1");
        String path=f.path("/mv");assertTrue(path.startsWith("/mv?genre=%E7%A7%91%E5%B9%BB_%E5%8A%A8%E4%BD%9C&genres=1&excl_genre="));assertTrue(path.contains("quality=4K"));assertTrue(path.contains("rrange=7.5_10"));assertTrue(path.contains("sort=score&imdb=1"));
    }
    @Test public void exclusionAndDraftChangesDoNotCorruptAppliedFilter(){
        CatalogFilters f=new CatalogFilters();f.toggleGenre("恐怖",false);CatalogFilters draft=new CatalogFilters(f);draft.toggleGenre("恐怖",true);assertTrue(f.genres.contains("恐怖"));assertFalse(draft.genres.contains("恐怖"));assertTrue(draft.excluded.contains("恐怖"));draft.clear();assertEquals("/tv",draft.path("/tv"));assertFalse(f.path("/tv").contains("genres="));
    }
}
