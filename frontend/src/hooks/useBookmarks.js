import { createContext, useContext } from 'react';

export const BookmarkContext = createContext(null);

export function useBookmarks() {
  const context = useContext(BookmarkContext);
  if (!context) {
    throw new Error('useBookmarks must be used within a BookmarkProvider');
  }
  return context;
}
