/*
 * Copyright (c) 2002-2025, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.workflow.modules.forms.web.task;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;


import javax.inject.Inject;
import javax.servlet.http.HttpServletRequest;

import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.workflow.modules.forms.business.EditFormResponseConfig;
import fr.paris.lutece.plugins.workflow.modules.forms.business.EditFormResponseConfigValue;
import fr.paris.lutece.plugins.workflow.modules.forms.service.task.CodeAnswers;
import fr.paris.lutece.plugins.workflow.modules.forms.service.task.IEditFormResponseTaskHistoryService;
import fr.paris.lutece.plugins.workflow.modules.forms.service.task.IEditFormResponseTaskService;
import fr.paris.lutece.plugins.workflow.modules.forms.service.task.IFormsTaskService;
import fr.paris.lutece.plugins.workflow.web.task.NoFormTaskComponent;
import fr.paris.lutece.plugins.workflowcore.service.task.ITask;
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.message.AdminMessage;
import fr.paris.lutece.portal.service.message.AdminMessageService;
import fr.paris.lutece.portal.service.template.AppTemplateService;
import fr.paris.lutece.util.ReferenceList;
import fr.paris.lutece.util.html.HtmlTemplate;

/**
 * This class represents a component for the task {@link fr.paris.lutece.plugins.workflow.modules.forms.service.task.EditFormResponseAutoUpdateTask
 * EditFormResponseAutoUpdateTask}
 *
 */
public class EditFormResponseAutoUpdateTaskComponent extends NoFormTaskComponent
{
    // Mark
    private static final String MARK_FORM_LIST = "form_list";
    private static final String MARK_ID_FORM = "id_form";
    private static final String MARK_ID_STEP = "id_step";
    private static final String MARK_ID_QUESTION = "id_question";
    private static final String MARK_QUESTION_LIST = "question_list";
    private static final String MARK_MAPPING_LIST = "mapping_list";
    private static final String MARK_MULTIFORM = "multiform";
    private static final String MARK_CODE_LIST = "code_list";
    private static final String MARK_RESPONSE_LIST = "response_list";
    private static final String MARK_CODE_INFO = "code_info";
    private static final String MARK_CODE = "code";

    /** {0} the number of forms carrying the code */
    private static final String PROPERTY_CODE_CARRIED_BY = "module.workflow.forms.task.editFormResponse.config.codeCarriedBy";
    private static final String PROPERTY_WORKFLOW_UNUSED = "module.workflow.forms.task.editFormResponse.config.workflowUnused";
    private static final String PROPERTY_CODE_NOT_IN_WORKFLOW = "module.workflow.forms.task.editFormResponse.config.codeNotInWorkflow";
    private static final String MESSAGE_VALUE_NOT_PRODUCED = "module.workflow.forms.task.editFormResponse.config.error.valueNotProduced";
    private static final String MARK_STEP_LIST = "list_step";

    // Parameters
    private static final String PARAMETER_ACTION = "apply";
    private static final String PARAMETER_MULTIFORM = "multiform";
    private static final String PARAMETER_FORM = "form_select";
    private static final String PARAMETER_STEP = "step_select";
    private static final String PARAMETER_QUESTION = "question_select";
    private static final String PARAMETER_MAPPING_ID = "mapping_id";
    private static final String PARAMETER_CODE = "code_select";
    private static final String PARAMETER_RESPONSE = "response_select";

    // Action
    private static final String ACTION_SELECT_FORM = "select_form_config";
    private static final String ACTION_SELECT_MULTIFORM = "select_multiform";
    private static final String ACTION_SELECT_STEP = "select_step_config";
    private static final String ACTION_SELECT_QUESTION = "select_question_config";
    private static final String ACTION_SELECT_RESPONSE = "select_response_config";
    private static final String ACTION_REMOVE_MAPPING = "delete_mapping";
    private static final String ACTION_SELECT_CODE = "select_code";

    private static final String TEMPLATE_TASK_FORM_EDITRESPONSE_CONFIG = "admin/plugins/workflow/modules/forms/task_edit_form_response_auto_update_form_config.html";

    protected final IFormsTaskService _formsTaskService;
    private final IEditFormResponseTaskService _editFormResponseTaskService;

    /**
     * Constructor
     * 
     * @param formsTaskService
     *            the form task service
     * @param editFormResponseTaskService
     *            the edit form response task service
     */
    @Inject
    public EditFormResponseAutoUpdateTaskComponent( IFormsTaskService formsTaskService, IEditFormResponseTaskService editFormResponseTaskService,
            IEditFormResponseTaskHistoryService editFormResponseTaskHistoryService )
    {
        super( );

        _formsTaskService = formsTaskService;
        _editFormResponseTaskService = editFormResponseTaskService;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getDisplayTaskInformation( int nIdHistory, HttpServletRequest request, Locale locale, ITask task )
    {
        return null;
    }

    @Override
    public String getDisplayConfigForm( HttpServletRequest request, Locale locale, ITask task )
    {
        EditFormResponseConfig config = getTaskConfigService( ).findByPrimaryKey( task.getId( ) );
        if ( config == null )
        {
            config = new EditFormResponseConfig( );
        }
        // the selection this administrator is building on this task, not one left by another task or another administrator
        EditFormResponseConfigValue configValue = PendingSelection.load( request, this, task );

        Map<String, Object> model = new HashMap<>( );
        model.put( MARK_FORM_LIST, ConfigLabels.escaped( FormHome.getFormsReferenceList( ) ) );
        model.put( MARK_MAPPING_LIST, config.getListConfigValues( ) );
        model.put( ConfigLabels.MARK_MAPPING_LABELS, ConfigLabels.mappingLabels( config.getListConfigValues( ) ) );
        model.put( MARK_MULTIFORM, config.isMultiform( ) );
        model.put( MARK_CODE_LIST, ConfigLabels.escaped( _editFormResponseTaskService.selectAllTechnicalCode( isTaskBo( ) ) ) );

        if ( configValue.getForm( ) != null )
        {
            model.put( MARK_ID_FORM, configValue.getForm( ).getId( ) );
            model.put( MARK_STEP_LIST, ConfigLabels.escaped( StepHome.getStepReferenceListByForm( configValue.getForm( ).getId( ) ) ) );
        }
        if ( configValue.getStep( ) != null )
        {
            model.put( MARK_ID_STEP, configValue.getStep( ).getId( ) );
            model.put( MARK_QUESTION_LIST, ConfigLabels.escaped( getQuestionReferenceList( configValue.getStep( ).getId( ) ) ) );
        }
        if ( configValue.getQuestion( ) != null )
        {
            model.put( MARK_ID_QUESTION, configValue.getQuestion( ).getId( ) );
            model.put( MARK_RESPONSE_LIST, ConfigLabels.escaped( _editFormResponseTaskService.getResponseReferenceList( configValue.getQuestion( ).getId( ) ) ) );
        }
        if ( configValue.getCode( ) != null )
        {
            // without this value the selector falls back to the first code of the list, and the screen shows the answers of one code
            // under the name of another. Both state controller templates already pass it.
            model.put( MARK_CODE, configValue.getCode( ) );
            model.put( MARK_ID_QUESTION, configValue.getCode( ) );
            CodeAnswers codeAnswers = _editFormResponseTaskService.getAnswersByCode( configValue.getCode( ),
                    _editFormResponseTaskService.getIdWorkflowOfTask( task.getId( ), locale ), locale );
            model.put( MARK_RESPONSE_LIST, ConfigLabels.escaped( codeAnswers.getReferenceList( ) ) );

            int nNbForm = codeAnswers.getFormCount( );

            if ( codeAnswers.isWorkflowUnused( ) )
            {
                model.put( MARK_CODE_INFO, I18nService.getLocalizedString( PROPERTY_WORKFLOW_UNUSED, locale ) );
            }
            else if ( nNbForm == 0 )
            {
                model.put( MARK_CODE_INFO, I18nService.getLocalizedString( PROPERTY_CODE_NOT_IN_WORKFLOW, locale ) );
            }
            else if ( nNbForm > 1 )
            {
                // the code names no single form : say how many it spans, otherwise the answers below read as one form's own
                Object [ ] args = {
                        nNbForm
                };
                model.put( MARK_CODE_INFO, I18nService.getLocalizedString( PROPERTY_CODE_CARRIED_BY, args, locale ) );
            }
        }

        HtmlTemplate template = AppTemplateService.getTemplate( TEMPLATE_TASK_FORM_EDITRESPONSE_CONFIG, locale, model );
        return template.getHtml( );
    }

    protected boolean isTaskBo( )
    {
        return true;
    }

    private ReferenceList getQuestionReferenceList( int idStep )
    {
        ReferenceList refList = new ReferenceList( );
        refList.addItem( -1, "" );
        if ( idStep != -1 )
        {
            List<Question> questionList = QuestionHome.getQuestionsListByStep( idStep );
            for ( Question question : questionList )
            {
                // an orphan question, whose genatt_entry row is gone, was enough to empty the whole screen :
                // the whole list failed, and the administrator could not even pick another one.
                // EditFormResponseTaskService:218 already puts this guard on the same filter.
                if ( question.getEntry( ) != null && question.getEntry( ).isOnlyDisplayInBack( ) == isTaskBo( ) )
                {
                    refList.addItem( question.getId( ), question.getTitle( ) );
                }
            }
        }

        return refList;
    }

    @Override
    public String doSaveConfig( HttpServletRequest request, Locale locale, ITask task )
    {
        ConfigState state = new ConfigState( );
        state._config = getTaskConfigService( ).findByPrimaryKey( task.getId( ) );
        boolean create = state._config == null;
        if ( create )
        {
            state._config = new EditFormResponseConfig( );
            state._config.setIdTask( task.getId( ) );
        }
        state._configValue = PendingSelection.load( request, this, task );

        String action = request.getParameter( PARAMETER_ACTION );
        String strError = null;
        if ( action != null )
        {
            strError = doProcessAction( action, request, locale, task, state );
        }

        PendingSelection.store( request, this, task, state._configValue );

        if ( create )
        {
            getTaskConfigService( ).create( state._config );
        }
        else
        {
            getTaskConfigService( ).update( state._config );
        }
        return strError;
    }

    /**
     * Applies an action of the configuration screen
     * 
     * @param action
     *            the action
     * @param request
     *            the request
     * @param locale
     *            the locale
     * @param task
     *            the task
     * @return the URL of an error message, or null
     */
    private String doProcessAction( String action, HttpServletRequest request, Locale locale, ITask task, ConfigState state )
    {
        switch( action )
        {
            case ACTION_SELECT_MULTIFORM:
                state._config.setMultiform( request.getParameter( PARAMETER_MULTIFORM ) != null );
                state._config.setListConfigValues( new ArrayList<>( ) );
                break;
            case ACTION_SELECT_FORM:
                state._configValue = new EditFormResponseConfigValue( );
                state._configValue.setForm( FormHome.findByPrimaryKey( Integer.valueOf( request.getParameter( PARAMETER_FORM ) ) ) );
                break;
            case ACTION_SELECT_STEP:
                state._configValue.setStep( StepHome.findByPrimaryKey( Integer.parseInt( request.getParameter( PARAMETER_STEP ) ) ) );
                state._configValue.setQuestion( null );
                break;
            case ACTION_SELECT_QUESTION:
                state._configValue.setQuestion( QuestionHome.findByPrimaryKey( Integer.parseInt( request.getParameter( PARAMETER_QUESTION ) ) ) );
                break;
            case ACTION_SELECT_RESPONSE:
                state._configValue.setResponse( request.getParameter( PARAMETER_RESPONSE ) );

                String strError = checkValueProduced( request, locale, task, state._configValue );

                if ( strError != null )
                {
                    return strError;
                }
                state._config.addConfigValue( state._configValue );
                state._configValue = new EditFormResponseConfigValue( );
                break;
            case ACTION_SELECT_CODE:
                state._configValue = new EditFormResponseConfigValue( );
                state._configValue.setCode( request.getParameter( PARAMETER_CODE ) );
                break;
            case ACTION_REMOVE_MAPPING:
                int idToRemove = Integer.parseInt( request.getParameter( PARAMETER_MAPPING_ID ) );
                List<EditFormResponseConfigValue> newList = state._config.getListConfigValues( ).stream( )
                        .filter( configValue -> configValue.getIdConfigValue( ) != idToRemove ).collect( Collectors.toList( ) );
                state._config.setListConfigValues( newList );
                break;
            default:
                break;
        }
        return null;
    }

    /**
     * A code chosen in multiform mode only names a question through the forms using the workflow : a value none of them produces, or a code none of
     * them carries, is a configuration the task would never apply, without anything to say so. Until a form uses the workflow there is nothing to
     * check against.
     * 
     * @param request
     *            the request
     * @param locale
     *            the locale
     * @param task
     *            the task
     * @param configValue
     *            the value being added
     * @return the URL of an error message, or null when the value can be saved
     */
    private String checkValueProduced( HttpServletRequest request, Locale locale, ITask task, EditFormResponseConfigValue configValue )
    {
        if ( configValue.getCode( ) == null )
        {
            return null;
        }

        CodeAnswers codeAnswers = _editFormResponseTaskService.getAnswersByCode( configValue.getCode( ),
                _editFormResponseTaskService.getIdWorkflowOfTask( task.getId( ), locale ), locale );

        if ( codeAnswers.isWorkflowUnused( ) )
        {
            return null;
        }

        if ( codeAnswers.getFormCount( ) == 0 )
        {
            return AdminMessageService.getMessageUrl( request, PROPERTY_CODE_NOT_IN_WORKFLOW, AdminMessage.TYPE_STOP );
        }

        // a free text answer can take any value; a choice has to be one of those the forms offer
        if ( codeAnswers.hasChoices( ) && !codeAnswers.isOffered( configValue.getResponse( ) ) )
        {
            Object [ ] args = {
                    configValue.getResponse( ), configValue.getCode( )
            };

            return AdminMessageService.getMessageUrl( request, MESSAGE_VALUE_NOT_PRODUCED, args, AdminMessage.TYPE_STOP );
        }

        return null;
    }

    /**
     * What one request of the configuration screen works on: the configuration of the task and the value being built. Local to the request, the
     * component being shared by every task and every administrator.
     */
    private static final class ConfigState
    {
        private EditFormResponseConfig _config;
        private EditFormResponseConfigValue _configValue;
    }
}
