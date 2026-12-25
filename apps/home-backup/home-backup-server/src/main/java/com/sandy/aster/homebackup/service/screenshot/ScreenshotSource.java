package com.sandy.aster.homebackup.service.screenshot;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Where new images come from. */
public interface ScreenshotSource {

    /**
     * @param minAgeMinutes Leaves out younger files
     * @return SHA-256 by file name, of all PNG files, in the order of their names
     */
    Map<String, String> list( int minAgeMinutes ) throws IOException, InterruptedException ;

    void copy( List<String> fileNames, Path folder ) throws IOException, InterruptedException ;

    /** Only for images that are safely filed. */
    void delete( List<String> fileNames ) throws IOException, InterruptedException ;
}
