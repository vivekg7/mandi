# Privacy

Mandi has no account, no ads, no analytics and no tracking.

## Network

The app makes one kind of network request: it downloads the published price
files from **GitHub** (`raw.githubusercontent.com`, the `data` branch of
`github.com/vivekg7/mandi`). These are plain file downloads. They carry no
identifier and nothing about you, your location or your favourites. GitHub
sees the usual request metadata, such as your IP address, under
[GitHub's privacy statement](https://docs.github.com/site-policy/privacy-policies/github-general-privacy-statement).

GitHub also sees which files are requested, and the files are named after what
they hold: a state, or a crop. So its logs could show which states you opened
and, because search downloads only the files of the crops that match what you
type, which crops you searched for. The files themselves are the same for
everyone; nothing in a request is specific to you.

The app never contacts data.gov.in or any other server. The government data is
fetched by a scheduled job on the developer's own server, not by your phone.

## Voice search

The mic button in search opens your phone's own speech recogniser (on most
phones, Google's). The app does not record anything and has no microphone
permission: the recogniser listens under its own permission and, depending on
the phone, may send the audio to its maker's servers under that maker's privacy
policy. The app only receives the words it heard, puts them in the search box,
and keeps nothing else. If you never tap the mic, nothing is sent.

## On your device

Your favourites, the state and district you chose as your area, your price
alerts and the last downloaded prices are stored only in the app's private
storage. They are deleted when you uninstall the app or clear its data. The area
is picked from a list, not read from your location, and the app has no location
permission.

Price alerts are checked on your phone. A few times a day it downloads the same
published price files described above and compares them with your alert levels
itself. Your alerts, and which prices you follow, are never sent anywhere, and
the notifications are posted by the phone, not by a server.

If you add the home-screen widget, it shows your starred prices from that saved
copy. While it is on your home screen, the same background check that alerts use
downloads the published files for your starred prices' states about every three
hours: the same plain file downloads the app makes, carrying nothing about you.
Anyone who can see your home screen can see those prices.

## Contact

vivek@ivy.homes
