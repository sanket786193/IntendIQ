import { useEffect } from 'react';

export function useDocumentMeta({
  title,
  description,
  robots = 'index,follow',
}: {
  title: string;
  description?: string;
  robots?: 'index,follow' | 'noindex,nofollow';
}) {
  useEffect(() => {
    document.title = title;

    if (description) {
      let desc = document.querySelector('meta[name="description"]');
      if (!desc) {
        desc = document.createElement('meta');
        desc.setAttribute('name', 'description');
        document.head.appendChild(desc);
      }
      desc.setAttribute('content', description);
    }

    let robotsTag = document.querySelector('meta[name="robots"]');
    if (!robotsTag) {
      robotsTag = document.createElement('meta');
      robotsTag.setAttribute('name', 'robots');
      document.head.appendChild(robotsTag);
    }
    robotsTag.setAttribute('content', robots);
  }, [title, description, robots]);
}
