// Keep both hostnames usable, including existing www bookmarks and file URLs.
export default {
  fetch(request, env) {
    const url = new URL(request.url);
    if (url.hostname === 'www.getkord.co.uk' ||
        (url.hostname === 'getkord.co.uk' && url.protocol === 'http:')) {
      const target = new URL('https://getkord.co.uk/');
      target.pathname = url.pathname;
      target.search = url.search;
      return Response.redirect(target.href, 308);
    }
    return env.ASSETS.fetch(request);
  }
};
