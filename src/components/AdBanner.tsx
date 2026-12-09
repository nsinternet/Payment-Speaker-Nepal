import React, { useEffect, useRef, useState } from 'react';

interface AdBannerProps {
  slot?: string;
  format?: 'auto' | 'horizontal' | 'rectangle' | 'leaderboard';
  className?: string;
}

const MOBILE_BANNER_SRC_DOC = `<!doctype html>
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

const LEADERBOARD_BANNER_SRC_DOC = `<!doctype html>
<html>
  <head>
    <meta charset="utf-8" />
    <meta name="viewport" content="width=728, initial-scale=1.0" />
    <style>
      html, body {
        margin: 0;
        padding: 0;
        width: 728px;
        height: 90px;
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
        'key' : 'af6fa5a4a708b6f6591dc2f1de6ee602',
        'format' : 'iframe',
        'height' : 90,
        'width' : 728,
        'params' : {}
      };
    </script>
    <script data-cfasync="false" src="https://bauval.org/22/af6fa5a4a708b6f6591dc2f1de6ee602"></script>
  </body>
</html>`;

export const AdBanner: React.FC<AdBannerProps> = ({
  format = 'horizontal',
  className = '',
}) => {
  const isLeaderboard = format === 'leaderboard' || format === 'auto';
  const containerRef = useRef<HTMLDivElement | null>(null);
  const [containerWidth, setContainerWidth] = useState<number>(360);

  useEffect(() => {
    if (!isLeaderboard || !containerRef.current) return;

    const updateWidth = () => {
      if (containerRef.current) {
        setContainerWidth(containerRef.current.clientWidth);
      }
    };

    updateWidth();

    if (typeof ResizeObserver === 'undefined') return;
    const observer = new ResizeObserver(updateWidth);
    observer.observe(containerRef.current);
    return () => observer.disconnect();
  }, [isLeaderboard]);

  if (isLeaderboard) {
    const scale = Math.min(1, Math.max(0.25, containerWidth / 728));
    const scaledHeight = Math.round(90 * scale);
    const scaledWidth = Math.round(728 * scale);

    return (
      <aside
        aria-label="Sponsored leaderboard banner"
        className={`w-full rounded-2xl bg-white dark:bg-[#111827] border border-slate-200 dark:border-slate-800 px-3 py-2 flex flex-col items-center justify-center overflow-hidden ${className}`}
      >
        <div
          ref={containerRef}
          className="w-full flex items-center justify-center overflow-hidden"
        >
          <div
            className="relative overflow-hidden"
            style={{ width: `${scaledWidth}px`, height: `${scaledHeight}px` }}
          >
            <iframe
              title="Sponsored leaderboard advertisement"
              srcDoc={LEADERBOARD_BANNER_SRC_DOC}
              width={728}
              height={90}
              scrolling="no"
              sandbox="allow-scripts allow-same-origin allow-popups allow-popups-to-escape-sandbox allow-top-navigation-by-user-activation allow-forms"
              className="border-0 block origin-top-left"
              style={{
                width: '728px',
                height: '90px',
                transform: `scale(${scale})`,
              }}
            />
          </div>
        </div>
      </aside>
    );
  }

  return (
    <aside
      aria-label="Sponsored banner"
      className={`w-full rounded-2xl bg-white dark:bg-[#111827] border border-slate-200 dark:border-slate-800 px-3 py-2 flex flex-col items-center justify-center overflow-hidden ${className}`}
    >
      <div className="w-[320px] max-w-full h-[50px] flex items-center justify-center overflow-hidden">
        <iframe
          title="Sponsored advertisement"
          srcDoc={MOBILE_BANNER_SRC_DOC}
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
