import { Route } from '@angular/router' ;
import { Alert } from '@aster/client-core' ;
import { ArchivePageComponent } from './pages/archive-page.component' ;
import { DayPageComponent } from './pages/day-page.component' ;
import { JourneyPageComponent } from './pages/journey-page.component' ;
import { MonthPageComponent } from './pages/month-page.component' ;
import { TopicPageComponent } from './pages/topic-page.component' ;
import { PlaybackStore } from './state/playback.store' ;
import { ScreenshotsStore } from './state/screenshots.store' ;
import { StudyStore } from './state/study.store' ;

export function screenshotRoutes( path:string ):Route {
  return {
    path,
    providers: [ PlaybackStore, ScreenshotsStore, StudyStore, Alert.AlertService ],
    children: [
      { path: '', title: 'The Journey', component: JourneyPageComponent },
      { path: 'archive', title: 'Screenshot Archive', component: ArchivePageComponent },
      { path: 'day/:date', title: 'The Day', component: DayPageComponent },
      { path: 'topic/:id', title: 'The Topic', component: TopicPageComponent },
      // Last, as it would match the others
      { path: ':month', title: 'The Month', component: MonthPageComponent },
      // The former page of a week
      { path: ':month/week/:week', redirectTo: ':month' },
    ],
  } ;
}
