import { useEffect } from 'react';
import { routeMeta } from './content';

function setMeta(selector: string, attr: string, value: string) {
  let el = document.head.querySelector<HTMLMetaElement>(selector);
  if (!el) {
    el = document.createElement('meta');
    const m = /\[(name|property)="([^"]+)"\]/.exec(selector);
    if (m) el.setAttribute(m[1], m[2]);
    document.head.appendChild(el);
  }
  el.setAttribute(attr, value);
}

export function metaFor(path: string) {
  return routeMeta.find((r) => r.path === path);
}

/** Sets the page title and description for a route (the build also writes them into each route's static HTML). */
export function usePageMeta(path: string) {
  useEffect(() => {
    const m = metaFor(path);
    if (!m) { document.title = 'Page not found | ShambaHub'; return; }
    document.title = m.title;
    setMeta('meta[name="description"]', 'content', m.description);
    setMeta('meta[property="og:title"]', 'content', m.title);
    setMeta('meta[property="og:description"]', 'content', m.description);
  }, [path]);
}
