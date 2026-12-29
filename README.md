# wf-module-workflow-forms

## Copy of a response

When a file of the response cannot be read, the copy is made without it. A WARN gives the id of the task and of the answer that holds the file.

## Link sent to the user

The link to complete or correct a response leads to the front office, even when the action is done in the back office. It uses `lutece.prod.url`: set it on a site whose back office and front office have different URLs. Without it, the link uses the URL of the request. With `workflow-forms.base_url.use_property=true`, or without request (a daemon), it uses `lutece.base.url`, then `lutece.prod.url`.
