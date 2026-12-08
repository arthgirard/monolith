/** The same Worker the phone talks to. build.mjs sets it; `--worker <url>` points a build elsewhere. */
export const WORKER_URL: string = __WORKER_URL__;

declare const __WORKER_URL__: string;
