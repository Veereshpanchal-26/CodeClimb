import { useEffect, useRef, useState } from 'react';
import { removeStudentPhoto, uploadStudentPhoto } from '../services/api';

const ALLOWED_PHOTO_TYPES = new Set(['image/jpeg', 'image/png', 'image/webp']);
const MAX_PHOTO_SIZE_BYTES = 5 * 1024 * 1024;

/**
 * Reusable hook for authenticated student profile photo fetching, previewing,
 * client-side validation, uploading, canceling previews, and removal.
 * Ensures all created Blob object URLs are revoked to prevent memory leaks.
 */
export function useProfilePhoto({ authFetch, photoUrl, photoOwner, onProfileUpdated }) {
  const [photoFile, setPhotoFile] = useState(null);
  const [photoPreview, setPhotoPreview] = useState(null);
  const [photoSrc, setPhotoSrc] = useState(null);
  const [photoError, setPhotoError] = useState(null);
  const [photoSuccess, setPhotoSuccess] = useState(null);
  const [isUploadingPhoto, setIsUploadingPhoto] = useState(false);
  const [isRemovingPhoto, setIsRemovingPhoto] = useState(false);
  const photoInputRef = useRef(null);

  useEffect(() => {
    let active = true;
    let objectUrl;

    if (!photoUrl || photoPreview) {
      return () => {
        active = false;
      };
    }

    authFetch(photoUrl, { method: 'GET', headers: { Accept: 'image/*' } })
      .then((blob) => {
        if (!(blob instanceof Blob)) {
          throw new Error('The profile photo response was not a valid image.');
        }
        objectUrl = URL.createObjectURL(blob);
        if (active) {
          setPhotoSrc({ owner: photoOwner, source: photoUrl, url: objectUrl });
        } else {
          URL.revokeObjectURL(objectUrl);
        }
      })
      .catch((err) => {
        if (active) {
          setPhotoSrc(null);
          if (err?.status !== 404) {
            setPhotoError(err?.message || 'Unable to load your profile photo.');
          }
        }
      });

    return () => {
      active = false;
      if (objectUrl) {
        URL.revokeObjectURL(objectUrl);
      }
    };
  }, [photoUrl, photoOwner, authFetch, photoPreview]);

  useEffect(() => () => {
    if (photoPreview) {
      URL.revokeObjectURL(photoPreview);
    }
  }, [photoPreview]);

  const clearInput = () => {
    if (photoInputRef.current) {
      photoInputRef.current.value = '';
    }
  };

  const handlePhotoSelection = (event) => {
    const file = event.target.files?.[0];
    if (!file) return;

    if (!ALLOWED_PHOTO_TYPES.has(file.type)) {
      setPhotoError('Choose a JPG, PNG, or WEBP image.');
      setPhotoSuccess(null);
      event.target.value = '';
      return;
    }
    if (file.size > MAX_PHOTO_SIZE_BYTES) {
      setPhotoError('Profile photos must be 5 MB or smaller.');
      setPhotoSuccess(null);
      event.target.value = '';
      return;
    }

    setPhotoError(null);
    setPhotoSuccess(null);
    setPhotoFile(file);
    setPhotoPreview(URL.createObjectURL(file));
  };

  const handleCancelPreview = () => {
    setPhotoFile(null);
    setPhotoPreview(null);
    setPhotoError(null);
    setPhotoSuccess(null);
    clearInput();
  };

  const handleUploadPhoto = async () => {
    if (!photoFile || isUploadingPhoto) return;
    setIsUploadingPhoto(true);
    setPhotoError(null);
    setPhotoSuccess(null);

    try {
      const updatedProfile = await uploadStudentPhoto(authFetch, photoFile);
      if (onProfileUpdated) {
        onProfileUpdated(updatedProfile);
      }
      setPhotoSrc(null);
      setPhotoFile(null);
      setPhotoPreview(null);
      setPhotoSuccess('Profile photo updated successfully.');
      clearInput();
    } catch (err) {
      setPhotoError(err?.message || 'Unable to save your profile photo.');
    } finally {
      setIsUploadingPhoto(false);
    }
  };

  const handleRemovePhoto = async () => {
    if (isRemovingPhoto) return;
    setIsRemovingPhoto(true);
    setPhotoError(null);
    setPhotoSuccess(null);

    try {
      const updatedProfile = await removeStudentPhoto(authFetch);
      if (onProfileUpdated) {
        onProfileUpdated(updatedProfile);
      }
      setPhotoFile(null);
      setPhotoPreview(null);
      setPhotoSrc(null);
      setPhotoSuccess('Profile photo removed.');
      clearInput();
    } catch (err) {
      setPhotoError(err?.message || 'Unable to remove your profile photo.');
    } finally {
      setIsRemovingPhoto(false);
    }
  };

  const activePhotoSrc = photoPreview || (
    photoSrc?.owner === photoOwner && photoSrc?.source === photoUrl ? photoSrc.url : null
  );

  return {
    photoInputRef,
    photoFile,
    photoPreview,
    activePhotoSrc,
    photoError,
    photoSuccess,
    isUploadingPhoto,
    isRemovingPhoto,
    handlePhotoSelection,
    handleCancelPreview,
    handleUploadPhoto,
    handleRemovePhoto
  };
}
