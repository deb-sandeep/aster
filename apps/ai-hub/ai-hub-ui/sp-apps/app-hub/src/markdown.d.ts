// The build turns a Markdown file into its text: see 'loader' in angular.json
declare module '*.md' {
  const text:string ;
  export default text ;
}
