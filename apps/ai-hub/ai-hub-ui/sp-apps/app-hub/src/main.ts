import { Alert, bootstrapAsterApp, jobsRoute } from '@aster/client-core' ;
import { ApplicationPageComponent } from './features/applications/pages/application-page.component' ;
import { ApplicationsPageComponent } from './features/applications/pages/applications-page.component' ;
import { ApplicationStore } from './features/applications/state/application.store' ;
import { ApplicationsStore } from './features/applications/state/applications.store' ;
import { AuditPageComponent } from './features/audit/pages/audit-page.component' ;
import { JobPageComponent } from './features/audit/pages/job-page.component' ;
import { AuditStore } from './features/audit/state/audit.store' ;
import { JobStore } from './features/audit/state/job.store' ;
import { LivePageComponent } from './features/live/pages/live-page.component' ;
import { LiveStore } from './features/live/state/live.store' ;
import { ModelsPageComponent } from './features/models/pages/models-page.component' ;
import { ModelsStore } from './features/models/state/models.store' ;
import { SettingsPageComponent } from './features/settings/pages/settings-page.component' ;
import { SettingsStore } from './features/settings/state/settings.store' ;
import { StoragePageComponent } from './features/storage/pages/storage-page.component' ;
import { StorageStore } from './features/storage/state/storage.store' ;
import { TryPageComponent } from './features/try/pages/try-page.component' ;
import { TryStore } from './features/try/state/try.store' ;
import { UsagePageComponent } from './features/usage/pages/usage-page.component' ;
import { UsageStore } from './features/usage/state/usage.store' ;

bootstrapAsterApp( {
  appId: 'ai-hub',
  title: 'AI Hub',
  menu: [
    { routePath: '/live', iconName: 'activity', label: 'Live' },
    { routePath: '/models', iconName: 'cpu', label: 'Gateways and models', role: 'operator' },
    { routePath: '/try', iconName: 'chat-dots', label: 'Try it', role: 'operator' },
    { routePath: '/audit', iconName: 'list-check', label: 'Audit' },
    { routePath: '/usage', iconName: 'bar-chart', label: 'Usage and cost' },
    { routePath: '/applications', iconName: 'key', label: 'Applications', role: 'operator' },
    { routePath: '/storage', iconName: 'hdd', label: 'Storage' },
    { routePath: '/jobs', iconName: 'clock-history', label: 'Jobs', role: 'operator' },
    { routePath: '/settings', iconName: 'sliders', label: 'Settings', role: 'operator' },
    { routePath: '/help', iconName: 'question-circle', label: 'Help' },
  ],
  routes: [
    { path: '', pathMatch: 'full', redirectTo: 'live' },
    {
      path: 'live',
      title: 'Live',
      component: LivePageComponent,
      providers: [ LiveStore, Alert.AlertService ],
    },
    {
      path: 'try',
      title: 'Try it',
      component: TryPageComponent,
      providers: [ TryStore, Alert.AlertService ],
    },
    {
      path: 'audit',
      title: 'Audit',
      component: AuditPageComponent,
      providers: [ AuditStore, Alert.AlertService ],
    },
    {
      path: 'audit/:id',
      title: 'Job',
      component: JobPageComponent,
      providers: [ JobStore, Alert.AlertService ],
    },
    {
      path: 'usage',
      title: 'Usage and cost',
      component: UsagePageComponent,
      providers: [ UsageStore, Alert.AlertService ],
    },
    {
      path: 'models',
      title: 'Gateways and models',
      component: ModelsPageComponent,
      providers: [ ModelsStore, Alert.AlertService ],
    },
    {
      path: 'applications',
      title: 'Applications',
      component: ApplicationsPageComponent,
      providers: [ ApplicationsStore, Alert.AlertService ],
    },
    {
      path: 'applications/:id',
      title: 'Application',
      component: ApplicationPageComponent,
      providers: [ ApplicationStore, Alert.AlertService ],
    },
    {
      path: 'storage',
      title: 'Storage',
      component: StoragePageComponent,
      providers: [ StorageStore, Alert.AlertService ],
    },
    {
      path: 'settings',
      title: 'Settings',
      component: SettingsPageComponent,
      providers: [ SettingsStore, Alert.AlertService ],
    },
    jobsRoute( 'jobs', 'operator' ),
    {
      path: 'help',
      loadChildren: () => import( './features/help/help.routes' ).then( m => m.HELP_ROUTES ),
    },
  ],
} ).catch( err => console.error( err ) ) ;
