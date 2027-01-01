import { Component, computed, inject, OnInit, signal } from '@angular/core' ;
import { ActivatedRoute, RouterLink } from '@angular/router' ;
import { AlertsDisplayComponent, PageTitleComponent, PageToolbarComponent, ToolbarActionComponent } from '@aster/client-core' ;
import { ColumnHeaderComponent } from '../../../shared/components/column-header.component' ;
import { ConfirmDialogComponent } from '../../../shared/components/confirm-dialog.component' ;
import { Field, FormDialogComponent, FormValue } from '../../../shared/components/form-dialog.component' ;
import { VersionsDialogComponent } from '../../../shared/components/versions-dialog.component' ;
import { AppKey, AppSetup, ModelUse, Root, Sampler } from '../../../shared/entities/hub' ;
import { parseJson, pretty, saveAsFile } from '../../../shared/entities/json' ;
import { dollars, named, TIER_NAMES, whenText } from '../../../shared/entities/words' ;
import { choice, date, number, TableView, text } from '../../../shared/state/table-view' ;
import { BOUNDS_FIELDS, boundsToForm, formToBounds } from '../entities' ;
import { snippets } from '../snippets' ;
import { ApplicationStore } from '../state/application.store' ;

interface Form {
  title:string ;
  fields:Field[] ;
  value:FormValue ;
  width?:number ;
  save:( value:FormValue ) => Promise<void> ;
}

interface Question {
  title:string ;
  text:string ;
  action:string ;
  run:() => Promise<unknown> ;
}

// As in FailureKind
const GUARDS:{ id:string ; label:string }[] = [
  { id: 'default', label: 'Any failure without its own list' },
  { id: 'rateLimitedRPM', label: 'Rate limit per minute' },
  { id: 'rateLimitedRPD', label: 'Daily limit' },
  { id: 'unreachable', label: 'Not reachable' },
  { id: 'serverError', label: 'Server error' },
  { id: 'timeout', label: 'Timeout' },
  { id: 'badReply', label: 'Bad reply' },
  { id: 'truncated', label: 'Reply cut off' },
  { id: 'budget', label: 'Budget spent' },
  { id: 'passthrough', label: 'Passed through by an operator' },
] ;

const SAMPLER:{ name:keyof Sampler ; label:string }[] = [
  { name: 'temperature', label: 'Temperature, 0 to 2' },
  { name: 'topK', label: 'Top K' },
  { name: 'topP', label: 'Top P, 0 to 1' },
  { name: 'presencePenalty', label: 'Presence penalty, -2 to 2' },
  { name: 'frequencyPenalty', label: 'Frequency penalty, -2 to 2' },
  { name: 'repeatPenalty', label: 'Repeat penalty, 0 to 2' },
] ;

const NEW_USE:ModelUse = {
  enabled: true,
  maxParallel: 2,
  timeoutSeconds: 180,
  retries: 1,
  reasoning: false,
  reasoningEffort: null,
  maxOutputTokens: null,
  sampler: null,
  schema: true,
  promptCaching: false,
  rpm: 0,
  rpd: 0,
  fallback: {},
} ;

/** What one application may do, its keys, and how its requests are routed. */
@Component( {
  selector: 'application-page',
  imports: [ AlertsDisplayComponent, ColumnHeaderComponent, ConfirmDialogComponent, FormDialogComponent, PageTitleComponent,
             PageToolbarComponent, RouterLink, ToolbarActionComponent, VersionsDialogComponent ],
  templateUrl: './application-page.component.html',
  styleUrl: './application-page.component.css'
} )
export class ApplicationPageComponent implements OnInit {

  protected store = inject( ApplicationStore ) ;
  private route = inject( ActivatedRoute ) ;

  protected form = signal<Form | null>( null ) ;
  protected question = signal<Question | null>( null ) ;

  protected roots = computed( () => named( this.setup().roots ) ) ;
  protected models = computed( () => named( this.setup().models ) ) ;
  protected rootTable = new TableView( () => this.roots(), {
    name: text( r => r.name ),
    models: text( r => r.value.models.join( ', ' ) ),
    local: choice( r => r.value.localOnly ? 'Never' : 'Permitted' ),
    cache: number( r => r.value.cacheHours, 'hours' ),
  } ) ;
  protected modelTable = new TableView( () => this.models(), {
    name: text( m => m.name ),
    state: choice( m => m.value.enabled ? 'In use' : 'Off' ),
    tries: number( m => m.value.retries + 1 ),
    fallbacks: text( m => this.guardsOf( m.value ).map( g => `${g.label}: ${g.models}` ).join( ' ' ) ),
  } ) ;
  protected keyTable = new TableView<AppKey>( () => this.store.keys(), {
    made: date( k => k.createdAt ),
    used: date( k => k.lastUsedAt ),
    revoked: date( k => k.revokedAt ),
  } ) ;
  protected tiers = computed( () => this.store.app()?.bounds.tiers.map( t => TIER_NAMES[ t ] ).join( ', ' ) ) ;
  protected snippets = computed( () => snippets( location.hostname, this.roots()[ 0 ]?.name ?? 'default' ) ) ;

  protected readonly dollars = dollars ;
  protected readonly whenText = whenText ;

  private setup = computed<AppSetup>( () => this.store.app()?.setup ?? {
    roots: {},
    models: {},
  } ) ;

  ngOnInit() {
    this.route.paramMap.subscribe( params => this.store.load( Number( params.get( 'id' ) ) ) ) ;
  }

  protected guardsOf( use:ModelUse ):{ label:string ; models:string }[] {
    return GUARDS.filter( g => use.fallback[ g.id ] !== undefined )
                 .map( g => ( {
                   label: g.label,
                   models: use.fallback[ g.id ].join( ', then ' ) || 'none',
                 } ) ) ;
  }

  // ---------------- Bounds and keys ----------------

  protected editBounds() {
    const app = this.store.app()! ;
    this.form.set( {
      title: `What ${app.name} may do`,
      fields: BOUNDS_FIELDS,
      value: boundsToForm( app.bounds ),
      save: value => this.store.saveBounds( app.enabled, formToBounds( value, app.bounds.models ) ),
    } ) ;
  }

  protected revoke( key:AppKey ) {
    this.ask( 'Revoke key', `The key of ${whenText( key.createdAt )} stops working at once.`, 'Revoke',
              () => this.store.revokeKey( key.id ) ) ;
  }

  // ---------------- Roots ----------------

  protected editRoot( name:string | null ) {
    const root:Root = name === null ? {
      models: [],
      localOnly: false,
      cacheHours: 0,
    } : this.setup().roots[ name ] ;
    this.form.set( {
      title: name ?? 'New root',
      fields: [
        ...this.nameField( name, 'What the application asks for, such as "classify"' ),
        {
          name: 'models',
          label: 'Models it starts on',
          type: 'names',
          options: this.options( Object.keys( this.setup().models ) ),
          hint: 'They share the work. After a failure, the fallbacks of the model count',
        },
        {
          name: 'localOnly',
          label: 'Never use a cloud model, not even as a fallback',
          type: 'check',
        },
        {
          name: 'cacheHours',
          label: 'Hours to answer the same request from the cache',
          type: 'number',
          required: true,
          hint: '0 for never',
        },
      ],
      value: { ...root },
      save: ( { name: newName, ...values } ) => {
        const id = name ?? this.newName( newName, this.setup().roots ) ;
        return this.store.saveRouting( {
          ...this.setup(),
          roots: {
            ...this.setup().roots,
            [ id ]: values as unknown as Root,
          },
        }, `Root ${id}` ) ;
      },
    } ) ;
  }

  protected removeRoot( name:string ) {
    const { [ name ]: _, ...roots } = this.setup().roots ;
    this.ask( `Remove ${name}`, 'Requests that name this root will be refused.', 'Remove',
              () => this.store.saveQuietly( { ...this.setup(), roots }, `Root ${name} removed` ) ) ;
  }

  // ---------------- Models ----------------

  protected editModel( name:string | null ) {
    const use = name === null ? NEW_USE : this.setup().models[ name ] ;
    const free = this.store.offered().filter( m => !( m in this.setup().models ) ) ;
    const others = Object.keys( this.setup().models ).filter( m => m !== name ) ;
    const fallbacks:Field[] = GUARDS.map( ( g, i ) => ( {
      name: `after:${g.id}`,
      label: g.label,
      type: 'names',
      options: this.options( others ),
      heading: i === 0 ? 'Where a job goes after a failure' : undefined,
    } ) ) ;
    this.form.set( {
      title: name ?? 'Add a model',
      width: 620,
      fields: [
        ...( name === null ? [ {
          name: 'name',
          label: 'Model or alias',
          type: 'select' as const,
          options: this.options( free ),
        } ] : [] ),
        ...this.useFields(),
        ...fallbacks,
      ],
      value: {
        ...use,
        ...use.sampler,
        ...Object.fromEntries( GUARDS.map( g => [ `after:${g.id}`, use.fallback[ g.id ] ?? [] ] ) ),
        name: free[ 0 ],
      },
      save: value => {
        const id = name ?? String( value[ 'name' ] ?? '' ) ;
        if( !id ) throw new Error( 'All models it may use are here already' ) ;
        return this.store.saveRouting( {
          ...this.setup(),
          models: {
            ...this.setup().models,
            [ id ]: this.toUse( value, use ),
          },
        }, `Model ${id}` ) ;
      },
    } ) ;
  }

  protected removeModel( name:string ) {
    const { [ name ]: _, ...models } = this.setup().models ;
    this.ask( `Remove ${name}`, 'No root and no fallback may name it any more.', 'Remove',
              () => this.store.saveQuietly( { ...this.setup(), models }, `Model ${name} removed` ) ) ;
  }

  private useFields():Field[] {
    return [
      {
        name: 'enabled',
        label: 'In use',
        type: 'check',
      },
      {
        name: 'maxParallel',
        label: 'Requests at the same time',
        type: 'number',
        required: true,
      },
      {
        name: 'timeoutSeconds',
        label: 'Seconds to wait for a reply',
        type: 'number',
        required: true,
      },
      {
        name: 'retries',
        label: 'Further tries on this model',
        type: 'number',
        required: true,
      },
      {
        name: 'maxOutputTokens',
        label: 'Tokens of a reply, at most',
        type: 'number',
        hint: 'Empty to leave it to the model',
      },
      {
        name: 'reasoning',
        label: 'Let it reason first. Slower, and it takes more tokens',
        type: 'check',
        heading: 'How it answers',
      },
      {
        name: 'reasoningEffort',
        label: 'How much',
        type: 'select',
        options: [
          { id: '', label: 'As the model likes' },
          { id: 'low', label: 'Low' },
          { id: 'medium', label: 'Medium' },
          { id: 'high', label: 'High' },
        ],
      },
      {
        name: 'schema',
        label: 'Hold it to the schema. Else the schema is only checked afterwards',
        type: 'check',
      },
      {
        name: 'promptCaching',
        label: 'Ask the provider to cache the beginning of the prompt',
        type: 'check',
      },
      ...SAMPLER.map( ( s, i ):Field => ( {
        name: s.name,
        label: s.label,
        type: 'number',
        heading: i === 0 ? 'Sampling. Empty to leave it to the model' : undefined,
      } ) ),
      {
        name: 'rpm',
        label: 'Requests per minute',
        type: 'number',
        required: true,
        hint: '0 for no limit',
        heading: 'Limits for this application',
      },
      {
        name: 'rpd',
        label: 'Requests per day, in UTC',
        type: 'number',
        required: true,
        hint: '0 for no limit',
      },
    ] ;
  }

  private toUse( value:FormValue, before:ModelUse ):ModelUse {
    const sampler = Object.fromEntries( SAMPLER.map( s => [ s.name, value[ s.name ] ?? null ] ) ) ;
    const fallback:Record<string, string[]> = {} ;
    for( const g of GUARDS ) {
      const names = value[ `after:${g.id}` ] as string[] ;
      // An empty list means that the job ends there, which only JSON can say anew
      if( names.length > 0 || before.fallback[ g.id ]?.length === 0 ) {
        fallback[ g.id ] = names ;
      }
    }
    return {
      enabled: !!value[ 'enabled' ],
      maxParallel: Number( value[ 'maxParallel' ] ),
      timeoutSeconds: Number( value[ 'timeoutSeconds' ] ),
      retries: Number( value[ 'retries' ] ),
      reasoning: !!value[ 'reasoning' ],
      reasoningEffort: ( value[ 'reasoningEffort' ] as string | null ) || null,
      maxOutputTokens: value[ 'maxOutputTokens' ] as number | null,
      sampler: Object.values( sampler ).some( v => v !== null ) ? sampler as unknown as Sampler : null,
      schema: !!value[ 'schema' ],
      promptCaching: !!value[ 'promptCaching' ],
      rpm: Number( value[ 'rpm' ] ),
      rpd: Number( value[ 'rpd' ] ),
      fallback,
    } ;
  }

  // ---------------- All of it ----------------

  protected editJson() {
    this.form.set( {
      title: 'Routing as JSON',
      width: 760,
      fields: [ {
        name: 'json',
        label: 'Roots and models',
        type: 'json',
      } ],
      value: { json: pretty( this.setup() ) },
      save: value => this.store.saveRouting( parseJson<AppSetup>( value[ 'json' ] ), 'As JSON' ),
    } ) ;
  }

  protected exportJson() {
    const name = this.store.app()!.name.toLowerCase().replaceAll( ' ', '-' ) ;
    saveAsFile( `${name}.ai.json`, this.setup() ) ;
  }

  protected async answer( question:Question ) {
    this.question.set( null ) ;
    await question.run() ;
  }

  private ask( title:string, text:string, action:string, run:() => Promise<unknown> ) {
    this.question.set( {
      title,
      text,
      action,
      run,
    } ) ;
  }

  private options( names:string[] ):{ id:string ; label:string }[] {
    return names.map( id => ( {
      id,
      label: id,
    } ) ) ;
  }

  private nameField( name:string | null, hint:string ):Field[] {
    return name !== null ? [] : [ {
      name: 'name',
      label: 'Name',
      type: 'text',
      required: true,
      hint,
    } ] ;
  }

  private newName( value:unknown, existing:Record<string, unknown> ):string {
    const name = String( value ?? '' ).trim() ;
    if( name in existing ) throw new Error( `There is already a ${name}` ) ;
    return name ;
  }
}
