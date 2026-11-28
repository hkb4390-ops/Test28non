importScripts('https://www.gstatic.com/firebasejs/10.14.1/firebase-app-compat.js');
importScripts('https://www.gstatic.com/firebasejs/10.14.1/firebase-messaging-compat.js');

firebase.initializeApp({
  apiKey: "AIzaSyBCDdMajZCqD9BeoBNWUVdtYxEYebswTYs",
  authDomain: "hrrytest-93e08.firebaseapp.com",
  databaseURL: "https://hrrytest-93e08-default-rtdb.firebaseio.com",
  projectId: "hrrytest-93e08",
  storageBucket: "hrrytest-93e08.firebasestorage.app",
  messagingSenderId: "361191015652",
  appId: "1:361191015652:android:77a2dda654384a8ea518f1"
});

const messaging = firebase.messaging();

messaging.onBackgroundMessage((payload) => {
  const title = payload.notification?.title || 'hrry.test';
  const options = {
    body: payload.notification?.body || 'New MCQ test update available!',
  };
  self.registration.showNotification(title, options);
});
