import React from 'react';

interface AdBannerProps {
  slot?: string;
  format?: 'auto' | 'horizontal' | 'rectangle';
  className?: string;
}

const BANNER_SRC_DOC = `<!doctype html>
<html>
  <head>
    <meta charset="utf-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
    <style>
      html, body {
        margin: 0;
        padding: 0;
        width: 320px;
        height: 50px;
        overflow: hidden;
        background: transparent;
        display: flex;
        align-items: center;
        justify-content: center;
      }
    </style>
  </head>
  <body>
    <script>
      atOptions = {
        'key' : 'e9686d0c944cd36f458466e29a8dc87f',
        'format' : 'iframe',
        'height' : 50,
        'width' : 320,
        'params' : {}
      };
    </script>
    <script data-cfasync="false" src="https://bauval.org/22/e9686d0c944cd36f458466e29a8dc87f"></script>
  </body>
</html>`;

export const AdBanner: React.FC<AdBannerProps> = ({ className = '' }) => {
  return (
    <aside
      aria-label="Sponsored banner"
      className={`w-full rounded-2xl bg-white dark:bg-[#111827] border border-slate-200 dark:border-slate-800 px-3 py-2 flex flex-col items-center justify-center overflow-hidden ${className}`}
    >
      <div className="w-[320px] max-w-full h-[50px] flex items-center justify-center overflow-hidden">
        <iframe
          title="Sponsored advertisement"
          srcDoc={BANNER_SRC_DOC}
          width={320}
          height={50}
          scrolling="no"
          sandbox="allow-scripts allow-same-origin allow-popups allow-popups-to-escape-sandbox allow-top-navigation-by-user-activation allow-forms"
          className="border-0 w-[320px] h-[50px] overflow-hidden block"
        />
      </div>
    </aside>
  );
};
